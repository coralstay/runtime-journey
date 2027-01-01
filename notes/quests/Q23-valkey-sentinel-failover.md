---
type: quest
id: Q23
status: todo
runtimes: [valkey]
---
# Q23 Valkey Sentinel 감시와 failover

> [[00-START-HERE|시작 안내]] · [[Q15-valkey-data-structures-and-memory|Q15 자료구조와 메모리]] · [[Q20-valkey-memory-and-recovery|Q20 메모리와 복구]] · [[valkey-map|Valkey 학습 지도]]

## 왜

Valkey Sentinel은 primary의 상태를 감시하고, 조건이 맞으면 replica를 primary로 승격하며 다른 replica를 새 primary에 재구성합니다. 애플리케이션은 Sentinel에서 현재 primary 주소를 다시 조회할 수 있어야 합니다. Sentinel 사용은 복제를 동기식으로 바꾸거나, 이미 acknowledged된 모든 쓰기를 failover 후에도 보존한다는 뜻은 아닙니다.

이 실험은 Valkey 8의 primary·replica 2개와 Sentinel 3개를 **외부 연결이 없는 Docker internal network**에 구성합니다. 이 환경에서만 인증 없는 `protected-mode no`를 사용하고, host port나 host volume을 게시하지 않습니다. 이 카드는 한 primary 장애와 Sentinel 승격을 보여 주며, network partition·다중 장애·실서비스 client 전환을 시험하지 않습니다.

## 읽을 곳

- [Valkey Sentinel](https://valkey.io/topics/sentinel/): 감시, quorum, failover와 구성 재작성
- [Sentinel client specification](https://valkey.io/topics/sentinel-clients/): 재연결 시 현재 primary를 다시 조회하는 client 동작
- [Valkey replication](https://valkey.io/topics/replication/): asynchronous replication, `WAIT`/`WAITAOF`와 내구성 한계
- [`SENTINEL` command](https://valkey.io/commands/sentinel/) · [`WAIT`](https://valkey.io/commands/wait/)

## 예측 먼저

개인 비공개 보관함에 `Q23 가설`을 만들고, 각 단계 전에 해당 관찰의 예측과 근거를 기록합니다.

| Valkey | 내 예측과 근거 |
|---|---|
| 1. Sentinel의 `quorum`은 감시 판정·failover 승인에서 어떤 역할을 할까? | |
| 2. 두 replica 중 승격 대상은 어떤 정보에 따라 선택될까? | |
| 3. primary가 사라진 뒤 기존 client가 이전 주소만 계속 사용하면 무엇이 필요할까? | |
| 4. 같은 client 연결에서 `SET` 뒤 `WAIT`를 실행하면 무엇을 확인하며, 그래도 어떤 durability 보장은 남지 않을까? | |

## 실험 A — 내부 network와 Valkey 인스턴스

초 단위 이름이 기존 network와 충돌하면 기존 network를 재사용하거나 삭제하지 말고 새 suffix를 붙입니다. 성공한 network ID를 기록하고 internal 여부를 확인합니다. 변수는 현재 shell에만 남으므로 cleanup이 끝날 때까지 IntelliJ의 같은 terminal session을 유지합니다.

```bash
RJ_VK_Q23_NET_NAME="rj-valkey-q23-$(date +%s)"
RJ_VK_Q23_NET_ID=$(docker network create --internal "$RJ_VK_Q23_NET_NAME")
printf '%s\n' "$RJ_VK_Q23_NET_ID"
docker network inspect --format 'id={{.Id}} internal={{.Internal}}' "$RJ_VK_Q23_NET_ID"
```

primary와 두 replica를 실행합니다. 명령 실패·빈 ID·이름 충돌이 있으면 즉시 멈춥니다. `protected-mode no`는 host port를 게시하지 않은 이 disposable internal network에서만 사용합니다.

```bash
RJ_VK_Q23_PRIMARY_NAME="rj-valkey-q23-primary-$(date +%s)"
RJ_VK_Q23_PRIMARY_ID=$(docker run --network "$RJ_VK_Q23_NET_NAME" \
  --name "$RJ_VK_Q23_PRIMARY_NAME" -d \
  valkey/valkey:8-alpine valkey-server --protected-mode no)
printf '%s\n' "$RJ_VK_Q23_PRIMARY_ID"
RJ_VK_Q23_PRIMARY_IP=$(docker inspect --format '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}' "$RJ_VK_Q23_PRIMARY_ID")
printf '%s\n' "$RJ_VK_Q23_PRIMARY_IP"

RJ_VK_Q23_REPLICA1_NAME="rj-valkey-q23-replica1-$(date +%s)"
RJ_VK_Q23_REPLICA1_ID=$(docker run --network "$RJ_VK_Q23_NET_NAME" \
  --network-alias q23-replica1 --name "$RJ_VK_Q23_REPLICA1_NAME" -d \
  valkey/valkey:8-alpine valkey-server --protected-mode no --replicaof "$RJ_VK_Q23_PRIMARY_IP" 6379)
printf '%s\n' "$RJ_VK_Q23_REPLICA1_ID"

RJ_VK_Q23_REPLICA2_NAME="rj-valkey-q23-replica2-$(date +%s)"
RJ_VK_Q23_REPLICA2_ID=$(docker run --network "$RJ_VK_Q23_NET_NAME" \
  --network-alias q23-replica2 --name "$RJ_VK_Q23_REPLICA2_NAME" -d \
  valkey/valkey:8-alpine valkey-server --protected-mode no --replicaof "$RJ_VK_Q23_PRIMARY_IP" 6379)
printf '%s\n' "$RJ_VK_Q23_REPLICA2_ID"
```

각 ID가 비어 있지 않은지 확인하고 `docker inspect`에서 network가 위에서 만든 internal network인지, host port가 published되지 않았는지 봅니다. 그 다음 primary와 replica 상태를 관찰합니다.

```bash
for ID in "$RJ_VK_Q23_PRIMARY_ID" "$RJ_VK_Q23_REPLICA1_ID" "$RJ_VK_Q23_REPLICA2_ID"; do
  for attempt in $(seq 1 30); do
    if docker exec "$ID" valkey-cli PING >/dev/null 2>&1; then break; fi
    sleep 1
  done
done
docker exec "$RJ_VK_Q23_PRIMARY_ID" valkey-cli PING
docker exec "$RJ_VK_Q23_PRIMARY_ID" valkey-cli INFO replication
docker exec "$RJ_VK_Q23_REPLICA1_ID" valkey-cli INFO replication
docker exec "$RJ_VK_Q23_REPLICA2_ID" valkey-cli INFO replication
```

## 실험 B — Sentinel 3개와 quorum 관찰

replica와 Sentinel 모두 앞에서 기록한 primary internal IP를 사용합니다. primary container가 종료된 뒤 DNS alias를 다시 조회하지 않도록 일관된 주소를 구성하며, IP가 비어 있으면 Sentinel을 만들지 말고 network 설정을 확인합니다. container를 제거하기 전까지 이 IP는 실험 주소로 유지됩니다. 각 Sentinel은 자기 설정 파일을 disposable container 내부 `/tmp`에 생성합니다. 세 명령의 Sentinel 이름·ID를 각각 기록하고 실패하면 다음 인스턴스를 만들지 말고 원인을 확인합니다.

```bash
RJ_VK_Q23_SENTINEL1_NAME="rj-valkey-q23-sentinel1-$(date +%s)"
RJ_VK_Q23_SENTINEL1_ID=$(docker run --network "$RJ_VK_Q23_NET_NAME" \
  --network-alias q23-sentinel1 --name "$RJ_VK_Q23_SENTINEL1_NAME" -d \
  -e Q23_PRIMARY_IP="$RJ_VK_Q23_PRIMARY_IP" --entrypoint sh valkey/valkey:8-alpine -c \
  'cat > /tmp/sentinel.conf <<EOF
port 26379
protected-mode no
sentinel monitor q23-group $Q23_PRIMARY_IP 6379 2
sentinel down-after-milliseconds q23-group 5000
sentinel failover-timeout q23-group 15000
sentinel parallel-syncs q23-group 1
EOF
exec valkey-sentinel /tmp/sentinel.conf')
printf '%s\n' "$RJ_VK_Q23_SENTINEL1_ID"

RJ_VK_Q23_SENTINEL2_NAME="rj-valkey-q23-sentinel2-$(date +%s)"
RJ_VK_Q23_SENTINEL2_ID=$(docker run --network "$RJ_VK_Q23_NET_NAME" \
  --network-alias q23-sentinel2 --name "$RJ_VK_Q23_SENTINEL2_NAME" -d \
  -e Q23_PRIMARY_IP="$RJ_VK_Q23_PRIMARY_IP" --entrypoint sh valkey/valkey:8-alpine -c \
  'cat > /tmp/sentinel.conf <<EOF
port 26379
protected-mode no
sentinel monitor q23-group $Q23_PRIMARY_IP 6379 2
sentinel down-after-milliseconds q23-group 5000
sentinel failover-timeout q23-group 15000
sentinel parallel-syncs q23-group 1
EOF
exec valkey-sentinel /tmp/sentinel.conf')
printf '%s\n' "$RJ_VK_Q23_SENTINEL2_ID"

RJ_VK_Q23_SENTINEL3_NAME="rj-valkey-q23-sentinel3-$(date +%s)"
RJ_VK_Q23_SENTINEL3_ID=$(docker run --network "$RJ_VK_Q23_NET_NAME" \
  --network-alias q23-sentinel3 --name "$RJ_VK_Q23_SENTINEL3_NAME" -d \
  -e Q23_PRIMARY_IP="$RJ_VK_Q23_PRIMARY_IP" --entrypoint sh valkey/valkey:8-alpine -c \
  'cat > /tmp/sentinel.conf <<EOF
port 26379
protected-mode no
sentinel monitor q23-group $Q23_PRIMARY_IP 6379 2
sentinel down-after-milliseconds q23-group 5000
sentinel failover-timeout q23-group 15000
sentinel parallel-syncs q23-group 1
EOF
exec valkey-sentinel /tmp/sentinel.conf')
printf '%s\n' "$RJ_VK_Q23_SENTINEL3_ID"
```

Sentinel이 primary·replica와 서로를 발견할 시간을 줍니다. 최대 30초 동안 각 Sentinel readiness를 확인하고, 실패하면 다음 단계로 가지 말고 해당 container log를 조사합니다. 한 Sentinel에서 초기 master 정보와 quorum 상태를 확인하고, 다른 Sentinel에서도 같은 조회를 반복해 관찰 차이를 기록합니다.

```bash
for ID in "$RJ_VK_Q23_SENTINEL1_ID" "$RJ_VK_Q23_SENTINEL2_ID" "$RJ_VK_Q23_SENTINEL3_ID"; do
  for attempt in $(seq 1 30); do
    if docker exec "$ID" valkey-cli -p 26379 PING >/dev/null 2>&1; then break; fi
    sleep 1
  done
done
sleep 5
docker exec "$RJ_VK_Q23_SENTINEL1_ID" valkey-cli -p 26379 SENTINEL MASTER q23-group
docker exec "$RJ_VK_Q23_SENTINEL1_ID" valkey-cli -p 26379 SENTINEL SENTINELS q23-group
docker exec "$RJ_VK_Q23_SENTINEL1_ID" valkey-cli -p 26379 SENTINEL CKQUORUM q23-group
```

연결 수나 quorum이 준비되지 않았다면 failover를 시작하지 않습니다. 세 Sentinel의 log, 기록한 primary IP, internal network 설정을 조사합니다.

## 실험 C — client write 확인과 Sentinel failover

먼저 primary에 접속해 sample key를 쓰고, **같은 CLI 연결을 유지한 채** 복제 확인 명령을 실행합니다. key 이름은 `q23:` prefix로 제한합니다.

```bash
docker exec -it "$RJ_VK_Q23_PRIMARY_ID" valkey-cli
```

```text
SET q23:acknowledged before-failure
WAIT 2 5000
INFO replication
```

명령 응답과 각 replica의 replication 상태를 먼저 기록합니다. `WAIT`는 지정한 replica 수의 acknowledgment를 기다리는 도구이지, Valkey를 강한 일관성의 동기 복제 시스템으로 바꾸거나 storage failure 내구성을 증명하지 않습니다. `\q`로 나옵니다.

이제부터는 이 카드에서 만든 primary ID만 강제 종료합니다. 다른 container·서비스에 이 명령을 사용하지 않습니다.

```bash
docker kill "$RJ_VK_Q23_PRIMARY_ID"
```

Sentinel이 failure를 감지하고 합의·승격할 때까지 관찰합니다. Docker Desktop의 scheduling 지연으로 Sentinel이 TILT mode에 들어가면 승격이 늦어질 수 있으므로 최대 120초만 기다립니다. 주소가 바뀐 뒤에도 `failover_in_progress`, `s_down` 상태가 사라질 때까지 제한 시간 안에서 확인합니다. 이 시간 안에 안정 상태가 되지 않으면 무한 대기하거나 replica를 수동 수정하지 말고 Sentinel·replica 로그를 기록합니다.

```bash
for attempt in $(seq 1 120); do
  RJ_VK_Q23_CURRENT_IP=$(docker exec "$RJ_VK_Q23_SENTINEL1_ID" \
    valkey-cli -p 26379 --raw SENTINEL GET-MASTER-ADDR-BY-NAME q23-group 2>/dev/null | head -n 1)
  RJ_VK_Q23_CURRENT_FLAGS=$(docker exec "$RJ_VK_Q23_SENTINEL1_ID" \
    valkey-cli -p 26379 --raw SENTINEL MASTER q23-group 2>/dev/null | awk 'previous == "flags" { print; exit } { previous = $0 }')
  case "$RJ_VK_Q23_CURRENT_FLAGS" in
    *failover_in_progress*|*s_down*|*o_down*) ;;
    *) if [ -n "$RJ_VK_Q23_CURRENT_IP" ] && [ "$RJ_VK_Q23_CURRENT_IP" != "$RJ_VK_Q23_PRIMARY_IP" ]; then break; fi ;;
  esac
  sleep 1
done
printf 'initial=%s sentinel-current=%s flags=%s\n' "$RJ_VK_Q23_PRIMARY_IP" "$RJ_VK_Q23_CURRENT_IP" "$RJ_VK_Q23_CURRENT_FLAGS"
docker exec "$RJ_VK_Q23_SENTINEL1_ID" valkey-cli -p 26379 SENTINEL MASTER q23-group
docker exec "$RJ_VK_Q23_SENTINEL1_ID" valkey-cli -p 26379 SENTINEL GET-MASTER-ADDR-BY-NAME q23-group
docker exec "$RJ_VK_Q23_SENTINEL2_ID" valkey-cli -p 26379 SENTINEL GET-MASTER-ADDR-BY-NAME q23-group
docker exec "$RJ_VK_Q23_SENTINEL3_ID" valkey-cli -p 26379 SENTINEL GET-MASTER-ADDR-BY-NAME q23-group
```

Sentinel이 가리키는 새 주소와 각 replica container의 IP·`INFO replication` 역할을 대조합니다. 승격된 replica에서 key를 확인하고, client 관점에서는 Sentinel을 통해 primary를 다시 찾는 절차가 필요하다는 점을 기록합니다.

```bash
docker inspect --format 'replica1={{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}' "$RJ_VK_Q23_REPLICA1_ID"
docker inspect --format 'replica2={{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}' "$RJ_VK_Q23_REPLICA2_ID"
docker exec "$RJ_VK_Q23_REPLICA1_ID" valkey-cli INFO replication
docker exec "$RJ_VK_Q23_REPLICA1_ID" valkey-cli GET q23:acknowledged
docker exec "$RJ_VK_Q23_REPLICA2_ID" valkey-cli INFO replication
docker exec "$RJ_VK_Q23_REPLICA2_ID" valkey-cli GET q23:acknowledged
```

어느 replica가 승격됐는지 직접 확인한 후 새 primary가 된 인스턴스에 추가 key를 쓰고, 다른 replica가 새 primary를 따르는지 확인합니다. 이미 연결된 client의 재접속·retry·중복 요청 처리와 업무 idempotency는 실제 client 코드에서 별도로 검증해야 합니다.

## RTO/RPO 및 범위

- RTO 측정 시작은 primary 실패를 감지한 시점, 종료는 새 primary에 대한 read/write 확인과 client 재발견 절차가 끝난 시점으로 미리 정의합니다.
- RPO 측정에는 마지막 acknowledged event, 승격 후 남아 있는 event, client가 기록한 시간·명령 응답을 사용합니다. 표본 key 하나의 관찰은 실제 서비스 데이터 손실률이 아닙니다.
- 이 실험은 Sentinel 단일-primary 장애의 로컬 승격만 봅니다. 3 Sentinel quorum이 네트워크 partition마다 안전한 결정을 한다는 증명, quorum 상실·다중 장애, persistence 복구, 실제 client failover는 다루지 않습니다.
- 비동기 복제와 `WAIT` 사용 여부에 따라 손실 가능성이 달라질 수 있습니다. 한 번의 실행 결과를 durability 보장으로 일반화하지 않습니다.

## 안전 종료

기록한 여섯 container ID와 network ID가 이 카드에서 방금 반환된 값인지 확인합니다. 그 값만 제거하고, 이름 검색 결과를 대상으로 일괄 정리하지 않습니다.

```bash
docker rm -fv "$RJ_VK_Q23_PRIMARY_ID" "$RJ_VK_Q23_REPLICA1_ID" \
  "$RJ_VK_Q23_REPLICA2_ID" "$RJ_VK_Q23_SENTINEL1_ID" \
  "$RJ_VK_Q23_SENTINEL2_ID" "$RJ_VK_Q23_SENTINEL3_ID"
docker network rm "$RJ_VK_Q23_NET_ID"
```

## 완료 조건

- [ ] failure detection, quorum, failover authorization, replica promotion을 서로 구분함
- [ ] 세 Sentinel이 보고한 master 주소와 실제 Valkey 역할을 대조함
- [ ] `WAIT`의 역할·한계와 비동기 복제의 손실 가능성을 설명함
- [ ] 실험에서 측정한 RTO/RPO를 목표치·운영 보장과 구분함