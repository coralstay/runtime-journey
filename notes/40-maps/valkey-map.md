---
type: map
technology: Valkey
version: 8
tags: [map, database, valkey]
---
# Valkey 8 학습 지도

> [[00-START-HERE|Home]] · [[Q15-valkey-data-structures-and-memory|Q15 Valkey 자료구조와 메모리]] · [Valkey Documentation](https://valkey.io/topics/)

Valkey는 데이터 구조 저장소로, cache·database·message broker·streaming 용도로 쓰입니다. 주된 데이터셋이 메모리에 있고 RDB/AOF 영속성과 복제·클러스터 기능을 선택할 수 있습니다. “in-memory”라는 말만으로 캐시 전용, 무영속성, 또는 무손실 복제를 추론하지 않습니다.

## 학습 순서

| 단계 | 다룰 모델과 실무 질문 | 주 자료 |
|---|---|---|
| Q15 시작 | key/value 자료구조 선택, 명령, TTL, memory 관찰, 단일 노드 CLI | [[Q15-valkey-data-structures-and-memory|Q15 Valkey 자료구조와 메모리]] |
| 자료구조·키 모델 | String, Hash, List, Set, Sorted Set, bitmap, HyperLogLog, geospatial, Streams; key namespace, cardinality, hot/big key, 연산 비용 | [Data types](https://valkey.io/topics/data-types), [Memory optimization](https://valkey.io/topics/memory-optimization) |
| 명령 실행·동시성 | 단일 명령의 atomicity, 주 명령 실행 경로와 I/O threading, pipelining, `MULTI`/`EXEC`/`DISCARD`, `WATCH`, Lua scripts/Functions; 긴 명령의 latency 영향 | [Introduction](https://valkey.io/topics/introduction), [Transactions](https://valkey.io/topics/transactions), [Latency](https://valkey.io/topics/latency) |
| 메모리 모델 | 객체/encoding·allocator 비용, `MEMORY USAGE`, `INFO MEMORY`, used memory vs RSS/fragmentation, TTL bookkeeping, background save copy-on-write | [Memory optimization](https://valkey.io/topics/memory-optimization), [Administration](https://valkey.io/topics/admin) |
| 만료·eviction | lazy/active expiry와 논리적 만료, `maxmemory`, `noeviction`, allkeys/volatile LRU·LFU/random/TTL 정책, 근사 알고리즘, miss/error 관측 | [Key eviction](https://valkey.io/topics/lru-cache), [Expire command](https://valkey.io/commands/expire/) |
| 영속성·복구 | RDB snapshot, AOF append/rewrite/fsync policy, 복구 시점과 손실 허용 범위, backup/restore, RDB/AOF rewrite의 메모리·latency 영향 | [Persistence](https://valkey.io/topics/persistence), [Administration](https://valkey.io/topics/admin) |
| 메시징·확장 | Pub/Sub의 전달 성격과 Streams consumer group, server-side scripting/functions, modules/search, client tracking; 각 기능의 보존·재처리 요구 | [Streams](https://valkey.io/topics/streams-intro), [Modules](https://valkey.io/topics/modules-intro) |
| 고가용성·분할 | async replication과 partial resync, replica lag, Sentinel failover, Cluster hash slots/resharding, multi-key 제약과 acknowledged write 손실 window | [Replication](https://valkey.io/topics/replication), [Sentinel](https://valkey.io/topics/sentinel), [Cluster specification](https://valkey.io/topics/cluster-spec) |
| 운영·보안 | ACL/TLS, protected access, latency/slowlog/INFO, benchmark 설계, backup 확인, upgrade/failover runbook, memory sizing | [Security](https://valkey.io/topics/security), [Latency](https://valkey.io/topics/latency), [Benchmark](https://valkey.io/topics/benchmark) |

## 특히 구분할 것

- 서버는 주로 명령을 순차 실행하지만 네트워크 I/O를 thread로 처리할 수 있습니다. “single-threaded”를 프로세스 전체에 thread가 없다는 뜻으로 읽지 않습니다. 버전별 I/O-thread 지원과 기본 설정을 확인합니다.
- 단일 명령의 atomicity, `MULTI`/`EXEC`의 연속 실행, `WATCH` optimistic abort, Lua/Function 실행, PostgreSQL의 isolation/rollback을 같은 보장으로 합치지 않습니다.
- TTL은 key의 만료 의미이고, `maxmemory` eviction은 메모리 압력에 따른 제거 정책입니다. 만료 직후 논리적 부재와 실제 메모리 회수 시점도 구분합니다.
- `allkeys-lru`/`allkeys-lfu` 이름은 완전 정확한 순위 알고리즘을 보장하지 않습니다. 문서가 설명하는 근사와 sampled eviction, workload hit rate를 함께 봅니다.
- `OBJECT ENCODING`과 compact encoding은 버전·크기 경계에 따라 달라질 수 있는 내부 구현입니다. 앱 데이터 계약이나 영구 serialization format으로 쓰지 않습니다.
- C 구현의 SDS·dictionary·listpack·quicklist·intset/skiplist 계열 표현과 전환 조건을 명령 결과만으로 확정하지 않습니다. Valkey 버전의 source/documentation과 실제 `OBJECT ENCODING` 관찰을 나란히 두고, 변경 가능한 구현 세부로 취급합니다.
- Pub/Sub와 Streams를 전달·보존·재처리·consumer group 관점에서 비교합니다. 메시징 요구에 따라 유실 허용, replay, acknowledgment 모델을 별도로 확인합니다.
- RDB와 AOF의 durability는 설정한 save/fsync 정책에 달렸습니다. replica 복제는 비동기일 수 있고 Cluster도 장애 구간의 acknowledged write 보존을 절대 보장하지 않으므로, Valkey를 자동으로 durable ledger처럼 사용하지 않습니다.
- RSS와 Valkey가 기록한 used memory는 달라질 수 있습니다. fragmentation, allocator pages, replication/AOF buffers와 snapshot copy-on-write를 분리해 관찰합니다.
- `MONITOR`, 큰 key 스캔, benchmark, 설정 변경은 production에 무심코 실행하지 않습니다. 여기서는 이름이 정해진 일회용 로컬 컨테이너에서만 실험합니다.

## 비교 확장

- PostgreSQL의 planner/index/transaction과 Valkey의 key lookup/명령/자료구조를 비교하되, 어느 한쪽을 다른 쪽의 단순 대체품으로 모델링하지 않습니다.
- [[postgresql-map|PostgreSQL-map]]과 Q10/Q12를 연결해 서버 메모리, 애플리케이션 heap, 동시성 보장, persistence를 서로 다른 계층으로 표시합니다.