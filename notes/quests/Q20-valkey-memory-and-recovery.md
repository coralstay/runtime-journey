---
type: quest
id: Q20
status: todo
runtimes: [valkey]
---
# Q20 Valkey 메모리 압력과 복구 진단

> [[00-START-HERE|시작 안내]] · [[Q15-valkey-data-structures-and-memory|Q15 자료구조와 메모리]] · [[valkey-map|Valkey 학습 지도]]

## 왜

Valkey 장애 대응에는 key의 논리적 상태뿐 아니라 `maxmemory`, eviction policy, allocator/RSS, RDB·AOF 설정과 재시작 복구 동작을 알아야 합니다. 이 카드는 메모리 압력과 persistence를 서로 다른 disposable server에서 관찰해 원인과 증거를 분리합니다. 단일 로컬 실험은 production의 장애·failover·내구성 목표를 대신 검증하지 않습니다.

## 읽을 곳

- [Valkey memory optimization](https://valkey.io/topics/memory-optimization) · [key eviction](https://valkey.io/topics/lru-cache)
- [`INFO`](https://valkey.io/commands/info/) · [`MEMORY`](https://valkey.io/commands/memory/) · [`CONFIG`](https://valkey.io/commands/config/)
- [Persistence](https://valkey.io/topics/persistence/) · [Administration](https://valkey.io/topics/admin/)
- [Replication](https://valkey.io/topics/replication/) — primary의 persistence와 replica의 failover 보장을 혼동하지 않습니다.

## 예측 먼저

저장소 밖의 개인 비공개 보관함에 `Q20 가설`을 만들고, 각 서버·단계 직전에 그 질문만 예측합니다.

| Valkey 1 | `maxmemory`와 eviction policy가 설정된 서버에 bounded key set을 기록하면 어떤 key·memory 지표를 관찰하게 될까? | |
| Valkey 2 | RDB snapshot 후 같은 컨테이너를 정상 재시작하면 무엇을 확인할 수 있고, host 장애에 대해서는 무엇을 알 수 없을까? | |
| Valkey 3 | RDB를 비활성화하고 AOF를 켠 별도 서버의 정상 재시작은 어떤 recovery 실험이 될까? | |
| Valkey 4 | `used_memory`, RSS, eviction 통계가 다른 방향으로 움직인다면 어떤 계층과 설정을 추가 확인해야 할까? | |

## 안전 규칙

- 아래 실험은 네트워크를 끈 새 컨테이너만 사용합니다. 포트 게시, volume/bind mount, 운영 endpoint를 추가하지 않습니다.
- 각 시작 명령이 성공하고 새 컨테이너 ID가 출력될 때만 그 ID를 저장해 사용합니다. 시작이 실패하거나 ID가 비면 중단하고, 기존 이름의 컨테이너에는 접속·중지·삭제하지 않습니다.
- 실험 컨테이너는 `--rm` 없이 시작합니다. 그래야 같은 컨테이너의 graceful restart를 관찰할 수 있습니다. 종료 시에는 아래에서 확인한 **이 카드가 만든 ID만** 제거합니다.
- Q15의 일반 자료구조 실험과 별개로 데이터를 지울 수 있는 새 인스턴스만 사용합니다. key pattern은 `q20:`으로 한정합니다.

## 실험 A — eviction과 메모리 계층

먼저 메모리 전용 새 Valkey 8 서버를 시작합니다. 시간 기반 이름이 이미 있다면 기존 컨테이너를 건드리지 말고 새 이름을 정합니다.

```bash
RJ_VALKEY_Q20_MEM_NAME="rj-valkey-q20-mem-$(date +%s)"
RJ_VALKEY_Q20_MEM_ID=$(docker run --network none --name "$RJ_VALKEY_Q20_MEM_NAME" \
  -d valkey/valkey:8-alpine)
```

ID가 비어 있지 않은지 확인하고 `docker inspect`로 네트워크가 `none`, mounts가 비어 있는지 확인한 뒤에만 다음 명령을 실행합니다.

```bash
printf '%s\n' "$RJ_VALKEY_Q20_MEM_ID"
docker inspect --format 'id={{.Id}} network={{.HostConfig.NetworkMode}} mounts={{json .Mounts}}' "$RJ_VALKEY_Q20_MEM_ID"
docker exec -it "$RJ_VALKEY_Q20_MEM_ID" valkey-cli
```

CLI에서 초기 설정·메모리 값을 확인합니다. 결과와 버전을 먼저 기록한 다음, 아래 격리 서버에 한해 메모리 제한·정책을 바꿉니다. `maxmemory`와 eviction policy는 이 전용 컨테이너에서만 변경합니다.

```text
INFO MEMORY
INFO STATS
CONFIG GET maxmemory
CONFIG GET maxmemory-policy
CONFIG SET maxmemory 8mb
CONFIG SET maxmemory-policy allkeys-lru
```

bounded load는 script가 512개 key에 각각 32 KiB 값을 넣습니다. 실행 전 반환값·eviction·key 수·memory 변화의 예측을 기록합니다.

```text
EVAL "for i=1,512 do redis.call('SET','q20:bulk:'..i,string.rep('x',32768)) end return redis.call('DBSIZE')" 0
DBSIZE
INFO MEMORY
INFO STATS
MEMORY USAGE q20:bulk:1
QUIT
```

`QUIT`은 CLI를 끝내고 IntelliJ 터미널 shell로 돌아갑니다. `maxmemory`에 따른 eviction은 workload·정책·내부 overhead에 좌우됩니다. 특정 수의 key가 남거나 RSS가 즉시 줄 것이라고 가정하지 않습니다. `INFO STATS`에서 eviction counter를, `INFO MEMORY`에서 used memory·RSS·fragmentation 관련 항목을 각각 기록합니다. `MEMORY USAGE`는 샘플 key 하나의 추정이며 전체 dataset의 정확한 비용이 아닙니다.

## 실험 B — RDB snapshot과 graceful restart

실험 A의 컨테이너와 독립된 새 RDB 서버를 만듭니다. 이름을 기존 컨테이너와 겹치지 않게 하고, **명령이 성공한 뒤 반환된 ID만** 이후 명령에 사용합니다.

```bash
RJ_VALKEY_Q20_RDB_NAME="rj-valkey-q20-rdb-$(date +%s)"
RJ_VALKEY_Q20_RDB_ID=$(docker run --network none --name "$RJ_VALKEY_Q20_RDB_NAME" \
  -d valkey/valkey:8-alpine)
printf '%s\n' "$RJ_VALKEY_Q20_RDB_ID"
```

먼저 새 서버의 설정을 읽고 기록합니다. 그다음 이 새 서버에만 sample key를 만들고 RDB snapshot을 명시적으로 요청합니다.

```bash
docker exec "$RJ_VALKEY_Q20_RDB_ID" valkey-cli CONFIG GET save
docker exec "$RJ_VALKEY_Q20_RDB_ID" valkey-cli CONFIG GET appendonly
docker exec "$RJ_VALKEY_Q20_RDB_ID" valkey-cli INFO persistence
docker exec "$RJ_VALKEY_Q20_RDB_ID" valkey-cli SET q20:rdb "checkpoint"
docker exec "$RJ_VALKEY_Q20_RDB_ID" valkey-cli SAVE
docker restart "$RJ_VALKEY_Q20_RDB_ID"
docker exec "$RJ_VALKEY_Q20_RDB_ID" valkey-cli PING
docker exec "$RJ_VALKEY_Q20_RDB_ID" valkey-cli GET q20:rdb
docker exec "$RJ_VALKEY_Q20_RDB_ID" valkey-cli INFO persistence
```

재시작이 완료되기 전에 `PING` 명령이 실패하면 반복해 readiness를 확인하고, 실패 원인을 `docker logs "$RJ_VALKEY_Q20_RDB_ID"`로 조사합니다. 정상 재시작 뒤 관찰한 key와 persistence 상태를 기록합니다. 이 검사는 같은 컨테이너의 writable layer를 보존한 graceful restart이며, 컨테이너 제거·호스트 손실·전원 장애나 원격 백업에서의 복구를 시험하지 않습니다.

## 실험 C — AOF 설정과 별도 재시작

이 실험은 앞선 RDB 파일과 분리된 서버에서 수행합니다. RDB snapshot을 끄고 AOF를 활성화해 persistence 경로를 하나씩 구분합니다.

```bash
RJ_VALKEY_Q20_AOF_NAME="rj-valkey-q20-aof-$(date +%s)"
RJ_VALKEY_Q20_AOF_ID=$(docker run --network none --name "$RJ_VALKEY_Q20_AOF_NAME" \
  -d valkey/valkey:8-alpine valkey-server --save "" --appendonly yes --appendfsync always)
printf '%s\n' "$RJ_VALKEY_Q20_AOF_ID"
```

새 ID를 확인한 후 설정과 AOF 준비 상태를 기록합니다. 그다음 sample key를 쓰고, RDB 실험과 같은 방식으로 graceful restart·readiness·key 조회를 수행합니다.

```bash
docker exec "$RJ_VALKEY_Q20_AOF_ID" valkey-cli CONFIG GET save
docker exec "$RJ_VALKEY_Q20_AOF_ID" valkey-cli CONFIG GET appendonly
docker exec "$RJ_VALKEY_Q20_AOF_ID" valkey-cli CONFIG GET appendfsync
docker exec "$RJ_VALKEY_Q20_AOF_ID" valkey-cli INFO persistence
docker exec "$RJ_VALKEY_Q20_AOF_ID" valkey-cli SET q20:aof "checkpoint"
docker exec "$RJ_VALKEY_Q20_AOF_ID" valkey-cli INFO persistence
docker restart "$RJ_VALKEY_Q20_AOF_ID"
docker exec "$RJ_VALKEY_Q20_AOF_ID" valkey-cli PING
docker exec "$RJ_VALKEY_Q20_AOF_ID" valkey-cli GET q20:aof
```

`appendfsync always`는 실험 서버의 쓰기 비용·설정을 바꾸는 명시적 조건이며, production 기본값으로 권하지 않습니다. 정상 종료를 이용한 이 실험으로 fsync·storage hardware·crash window의 실제 durability를 증명하지 않습니다. RDB/AOF의 snapshot·rewrite·복구 시점과 fsync 의미는 공식 문서에서 별도로 읽습니다.

## 운영 판단과 cleanup

- 메모리 부족 사건에서는 key 크기·자료구조·hot key·maxmemory 정책·evicted key의 업무 의미·replication/AOF buffer·RSS/fragmentation을 서로 나눠 조사합니다.
- TTL 만료와 eviction, persistence 설정과 백업, primary의 재시작과 replica failover는 다른 사건입니다.
- Sentinel/Cluster, replica lag, acknowledged write 손실, backup 외부 보관·복구 목표는 이 단일 로컬 실험 범위 밖입니다.
- Sentinel quorum·자동 승격과 비동기 복제의 손실 한계는 [[Q23-valkey-sentinel-failover|Q23 Valkey Sentinel failover]]에서, JVM과 데이터 계층을 함께 보는 단계형 운영 훈련은 [[Q24-incident-recovery-game-day|Q24 복합 장애 game day]]에서 이어서 다룹니다.
- 실험 후 각 변수의 실제 ID 출력과 대조하고, 확인한 ID만 아래 loop로 제거합니다. 같은 shell session에서 변수가 유지되는 동안 실행합니다. ID가 비었거나 확인되지 않으면 cleanup 명령을 실행하지 않습니다.

```bash
for ID in "$RJ_VALKEY_Q20_MEM_ID" "$RJ_VALKEY_Q20_RDB_ID" "$RJ_VALKEY_Q20_AOF_ID"; do
  if [ -n "$ID" ]; then
    docker rm -f "$ID"
  fi
done
```

## 완료 조건

- [ ] bounded load 전후의 설정·eviction·memory 지표를 나눠 기록함
- [ ] RDB와 AOF 실험을 독립 인스턴스에서 수행하고 관찰 조건을 기록함
- [ ] graceful restart 결과와 crash/failover durability 주장을 분리함
- [ ] memory pressure 증상에 대응할 추가 metric과 제한된 rollback/복구 계획을 개인 기록에 작성함