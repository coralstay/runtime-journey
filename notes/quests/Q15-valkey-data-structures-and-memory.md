---
type: quest
id: Q15
status: todo
runtimes: [valkey]
---
# Q15 Valkey 자료구조와 메모리

> [[00-START-HERE|Home]] · [[valkey-map|Valkey-map]] · 데이터베이스 실험은 `make q` 대상이 아닙니다.

## 왜
Valkey는 여러 자료구조와 명령을 제공하는 in-memory 데이터 구조 서버입니다. 캐시 전용이라고 단정하지 않습니다. 명령 실행, 만료, eviction, 메모리 계측, 영속성은 서로 다른 모델이므로 실제 관측값과 보장 범위를 분리합니다. 이 짧은 실험은 단일 로컬 노드의 몇 가지 기능만 다루며, 운영·장애 복구 전체를 검증하지 않습니다.

## 읽을 곳
- [Valkey Introduction](https://valkey.io/topics/introduction) · [Data types](https://valkey.io/topics/data-types)
- [Transactions](https://valkey.io/topics/transactions) · [Memory optimization](https://valkey.io/topics/memory-optimization)
- [Key eviction](https://valkey.io/topics/lru-cache) · [Persistence](https://valkey.io/topics/persistence)

## 예측 먼저
저장소 밖의 개인 비공개 보관함에 `Q15 가설`을 만들고 먼저 모델과 근거를 씁니다. 이 카드는 공개 기준본이며 개인 예측·실제 결과를 저장소에 추가하지 않습니다.

| H | 묻는 것 | 내 예측 / 근거 |
|---|---|---|
| Valkey 1 | session, profile, unique tags, ranking, event history에 어떤 자료구조와 연산을 고를까? | |
| Valkey 2 | TTL 만료와 `maxmemory` eviction은 어떤 상태·관측값·업무 의미가 다를까? | |
| Valkey 3 | `used_memory`, dataset 크기, RSS가 어떤 상황에서 서로 다르게 보일까? | |
| Valkey 4 | 단일 명령, `MULTI`/`EXEC`, `WATCH`, Lua/function, 비동기 replica가 보장하는 범위는 무엇일까? | |
| Valkey 5 | RDB와 AOF는 재시작 복구·디스크 쓰기·손실 허용 범위에서 어떻게 다를까? | |

### 더 생각해 볼 질문
- Valkey 1에서 같은 태그를 두 번 추가하면 응답과 이후 조회 결과는 어떨까? `SADD`와 `SMEMBERS`를 따로 예측하고 [자료구조 설명](https://valkey.io/topics/data-types/)과 대조합니다.
- Valkey 2·Valkey 3에서 TTL이 지난 키의 조회와 메모리 지표는 어떻게 달라질까? 시간과 `TTL`, `GET`, `INFO MEMORY`를 기록하고 [만료](https://valkey.io/commands/expire/)와 [INFO](https://valkey.io/commands/info/)를 확인합니다. 이 관찰만으로 eviction을 시험하지는 않습니다.
- Valkey 4에서 A가 `WATCH`한 key를 B가 변경한 다음 A가 `EXEC`하면 무엇이 일어날까? 두 세션의 명령 순서와 응답을 예측하고 [Transactions](https://valkey.io/topics/transactions/)를 읽습니다.
- Valkey 5에서 현재 영속성 설정 조회만으로 재시작 후 복구에 관해 무엇을 알 수 있고, 무엇은 별도 실험이 필요할까? [Persistence](https://valkey.io/topics/persistence/)와 비교합니다.

## 따라 하며 생각하기

실험 전에 아래 기록 틀을 개인 보관함의 `Q15 가설`에 옮깁니다. 각 CLI 명령 묶음은 실행 전에 응답 형식과 상태 변화를 예측하고, 실행한 뒤 실제 출력·키·시간·서버 설정을 기록합니다. 결과를 미리 적지 않습니다. `make notes`는 저장소 밖의 이 기록을 검사하지 않습니다.

| 실험 | 먼저 적을 내 예측·근거 | 관찰 후 기록할 실제·조건 |
|---|---|---|
| A: 자료구조·만료 | 명령 응답, key의 값/종류, TTL 관찰 | Valkey 버전, 명령, 응답, 경과 시간 |
| B: 동시성 | A·B의 명령 순서와 `EXEC` 결과 | 각 세션의 전체 순서·응답 |
| B: 영속성 | 설정 조회로 알 수 있는 것과 알 수 없는 것 | 조회 결과와 확인하지 못한 항목 |

한 번에 하나의 key나 조건만 바꿉니다. 오류가 나면 먼저 오타, key type, 접속한 인스턴스를 확인합니다. 관찰이 예상과 달라도 단일 명령의 결과를 SQL transaction의 rollback, eviction, 재시작 후 복구 보장으로 일반화하지 않습니다.

## 격리 실험 서버 준비

포트를 열지 않고 네트워크가 없는 일회용 컨테이너에 `docker exec`로 접속합니다. host volume/bind mount는 연결하지 않습니다. 컨테이너 이름이 이미 사용 중이면 기존 리소스를 지우지 말고 다른 이름을 사용합니다.

```bash
RJ_VALKEY=$(docker run --rm --network none --name rj-valkey-q15 \
  -d valkey/valkey:8-alpine)
```

명령이 실패하거나 `RJ_VALKEY`가 비어 있으면 **중단**합니다. 기존 컨테이너에 접속·중지하지 말고 이름 충돌 등을 해결한 뒤 다시 시작하세요. 성공했다면 `printf '%s\n' "$RJ_VALKEY"`로 새 컨테이너 ID를 확인하고 아래 명령과 정리에 **그 ID만** 사용합니다. 두 번째 터미널에서도 확인한 ID를 `RJ_VALKEY`에 다시 지정하세요.

```bash
docker exec -it "$RJ_VALKEY" valkey-cli
```

## 실험 A — 자료구조와 key 단위 만료

아래 명령을 입력하기 전에 반환 형식, 이후 조회 결과, 자료구조별로 가능한 원자적 연산을 예측합니다. 키는 모두 `q15:` prefix의 격리 인스턴스 안에 둡니다.

```text
SET q15:session:alpha "active" EX 600
GET q15:session:alpha
TTL q15:session:alpha

HSET q15:user:1 name "Ada" tier "study"
HGETALL q15:user:1

SADD q15:tags:1 "jvm" "database" "jvm"
SMEMBERS q15:tags:1

ZADD q15:rank 8 "alpha" 12 "beta"
ZRANGE q15:rank 0 -1 WITHSCORES

XADD q15:events * kind "opened-card" user "learner"
XRANGE q15:events - +

TYPE q15:user:1
OBJECT ENCODING q15:user:1
MEMORY USAGE q15:user:1
INFO MEMORY
```

`OBJECT ENCODING`은 해당 버전의 내부 표현을 관찰하는 명령이지 애플리케이션이 의존할 안정적인 wire format이 아닙니다. 작은 샘플 하나의 메모리 측정치를 모든 key 크기와 cardinality에 일반화하지 말고, 크기·필드 수·TTL을 바꿔 반복합니다.
이 명령 묶음은 TTL과 현재 메모리 지표를 관찰하지만, `maxmemory` 정책별 eviction을 직접 유발하지는 않습니다. 메모리 압력 실험은 별도 격리 설정과 반복 가능한 표본이 필요하며 운영 서버에서는 수행하지 않습니다.

## 실험 B — 동시성과 영속성 모델

1. 두 CLI 세션으로 같은 key를 바꾸며 단일 명령과 `MULTI`/`EXEC`을 비교합니다. 이어서 세션 A가 `WATCH`한 key를 세션 B가 변경한 뒤 A가 `EXEC`할 때의 경우를 예측하고 관찰합니다.
2. `INFO persistence`, `INFO replication`, `CONFIG GET appendonly`, `CONFIG GET save`로 현재 격리 서버의 설정·상태를 읽습니다. 설정을 바꾸거나 운영 서버에서 `MONITOR`를 실행하지 않습니다.
3. RDB snapshot, AOF fsync 정책, replica의 비동기 동작을 원문에서 읽고 “빠르다/메모리에 있다”만으로 내구성과 장애 후 데이터 보존을 추론하지 않습니다.
4. TTL이 지난 직후의 가시성, 실제 메모리 회수, eviction을 별도 관찰 항목으로 둡니다. 시간 경과와 eviction은 같은 사건으로 취급하지 않습니다.

## 판정 뒤 넓히기

각 관찰은 Valkey 8 단일 노드·현재 설정·현재 workload에만 해당합니다. 예를 들어 한 번의 `MULTI`/`EXEC` 관찰만으로 SQL의 ACID rollback, replica failover 시 내구성, Cluster 전체의 원자성을 결론 내릴 수 없습니다. 지도에서 기능별 보장과 실패 조건을 별도 실험으로 이어 갑니다.

- 자료구조별 key 설계·복잡도·hot key·큰 aggregate·pipelining·Streams/Pub/Sub·Functions/modules는 [[valkey-map|Valkey-map]] 순서로 확장합니다.
- eviction·used memory/RSS·RDB/AOF 재시작 관찰은 [[Q20-valkey-memory-and-recovery|Q20 Valkey 메모리 압력과 복구 진단]]에서 별도 일회용 서버로 이어서 실험합니다.
- `maxmemory`, `noeviction`, `allkeys-*`와 `volatile-*`, 근사 LRU/LFU, allocator fragmentation, replication/AOF buffer, background save의 copy-on-write를 각각 별도 예측으로 나눕니다.
- Sentinel과 Cluster의 고가용성·분할, async replication의 write-loss window, ACL/TLS·backup·monitoring은 로컬 단일 서버 실험과 분리해 읽습니다.
- PostgreSQL의 ACID 트랜잭션과 Valkey 명령/transaction semantics는 같은 것으로 가정하지 말고 보장별로 비교합니다.

## 정리

실험 후 컨테이너를 중지합니다. `--rm`과 볼륨 미지정 때문에 컨테이너와 안의 key가 제거됩니다.

```bash
docker stop "$RJ_VALKEY"
```