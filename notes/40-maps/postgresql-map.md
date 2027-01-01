---
type: map
technology: PostgreSQL
version: 19
tags: [map, database, postgresql]
---
# PostgreSQL 19 학습 지도

> [[00-START-HERE|Home]] · [[Q14-postgresql-modeling-and-concurrency|Q14 PostgreSQL 모델링과 동시성]] · 기준 자료: [PostgreSQL 19 Documentation](https://www.postgresql.org/docs/19/)

PostgreSQL은 관계형 DBMS이자 client/server 데이터베이스 서버입니다. 정규화는 데이터 모델의 설계 기준이고, MVCC·backend process·memory context·WAL은 서버의 실행·저장 모델입니다. 이 지도는 핵심 내장 기능과 실무에서 반복해 만나는 운영 경로를 안내합니다. 확장 생태계 전체를 망라한 목록은 아닙니다.

## 학습 순서

| 단계 | 다룰 모델과 실무 질문 | 주 자료 |
|---|---|---|
| Q14 시작 | 엔터티·후보키·함수 종속성·이상, 제약, 두 세션의 snapshot과 row lock | [[Q14-postgresql-modeling-and-concurrency|Q14 PostgreSQL 모델링과 동시성]] |
| 모델링 | 1NF, 2NF, 3NF, BCNF, 4NF, 5NF; 복합키·부분/이행 종속성, lossless decomposition·dependency preservation, denormalization 근거 | [Rochester DB design](https://www.cs.rochester.edu/courses/261/spring2018/lectures/l12.pdf), [DDL Constraints](https://www.postgresql.org/docs/19/ddl-constraints.html) |
| SQL과 스키마 | schemas/search_path, 타입, NULL, identity/generated, PK/UNIQUE/FK/CHECK/EXCLUDE, deferrable constraints, views/materialized views, functions·triggers, `COPY` | [Data Definition](https://www.postgresql.org/docs/19/ddl.html), [Constraints](https://www.postgresql.org/docs/19/ddl-constraints.html) |
| 트랜잭션과 락 | ACID, `READ COMMITTED`/`REPEATABLE READ`/`SERIALIZABLE`, MVCC snapshot, row/table/page/predicate/advisory locks, deadlock·retry·timeouts, `NOWAIT`/`SKIP LOCKED` | [MVCC](https://www.postgresql.org/docs/19/mvcc.html), [Explicit Locking](https://www.postgresql.org/docs/19/explicit-locking.html), [Lock Monitoring](https://www.postgresql.org/docs/19/monitoring-locks.html) |
| 인덱스와 질의 계획 | B-tree/Hash/GiST/SP-GiST/GIN/BRIN, multicolumn·partial·expression·covering index, statistics, planner, `EXPLAIN (ANALYZE, BUFFERS)`와 실측 위험 | [Indexes](https://www.postgresql.org/docs/19/indexes.html), [Using EXPLAIN](https://www.postgresql.org/docs/19/using-explain.html), [Planner Statistics](https://www.postgresql.org/docs/19/planner-stats.html) |
| 저장·메모리·회수 | heap/page/tuple, TOAST, visibility/free-space map, shared buffers와 OS page cache, per-connection backend, private memory contexts, `work_mem` per sort/hash operation, `maintenance_work_mem`, WAL buffers | [Architecture](https://www.postgresql.org/docs/19/tutorial-arch.html), [Resource Consumption](https://www.postgresql.org/docs/19/runtime-config-resource.html), [`pg_backend_memory_contexts`](https://www.postgresql.org/docs/19/view-pg-backend-memory-contexts.html), [Storage](https://www.postgresql.org/docs/19/storage.html) |
| MVCC 유지·내구성 | dead tuples, `VACUUM`/autovacuum·freeze/XID wraparound, checkpoints, WAL·crash recovery·archive/PITR, backup/restore | [Routine Vacuuming](https://www.postgresql.org/docs/19/routine-vacuuming.html), [WAL Introduction](https://www.postgresql.org/docs/19/wal-intro.html), [Backup and Restore](https://www.postgresql.org/docs/19/backup.html) |
| 실무 기능과 성능 | partitioning, JSON/JSONB, full-text search, window functions, CTE, FDW, extensions, connection pooling, query/lock/I/O monitoring, `pg_stat_statements` | [Partitioning](https://www.postgresql.org/docs/19/ddl-partitioning.html), [JSON Types](https://www.postgresql.org/docs/19/datatype-json.html), [Monitoring](https://www.postgresql.org/docs/19/monitoring-stats.html), [Extensions](https://www.postgresql.org/docs/19/contrib.html) |
| 보안·고가용성 | roles/privileges, `pg_hba.conf`, TLS, row-level security, physical/streaming vs logical replication, synchronous policy, failover/slot lag | [Client Authentication](https://www.postgresql.org/docs/19/client-authentication.html), [Row Security](https://www.postgresql.org/docs/19/ddl-rowsecurity.html), [Replication](https://www.postgresql.org/docs/19/high-availability.html), [Logical Replication](https://www.postgresql.org/docs/19/logical-replication.html) |

## 락 종류와 관찰

- **Table-level lock mode 8종**: `ACCESS SHARE`, `ROW SHARE`, `ROW EXCLUSIVE`, `SHARE UPDATE EXCLUSIVE`, `SHARE`, `SHARE ROW EXCLUSIVE`, `EXCLUSIVE`, `ACCESS EXCLUSIVE`. 먼저 lock conflict matrix를 보고 각 SQL/DDL 명령이 잡는 mode를 예측합니다. 일반 `SELECT`의 `ACCESS SHARE`는 `ACCESS EXCLUSIVE`와만 충돌합니다.
- **Row-level lock mode 4종**: `FOR UPDATE`, `FOR NO KEY UPDATE`, `FOR SHARE`, `FOR KEY SHARE`. `SELECT ... FOR ...`와 `UPDATE`가 고르는 강도·충돌을 비교하고, row lock이 transaction 끝날 때까지 유지되는 조건을 봅니다.
- **다른 락**: 짧은 page-level lock, application이 협력해야 하는 session/transaction advisory lock, `SERIALIZABLE`의 predicate lock/SSI dependency. Predicate lock은 일반 blocking lock과 목적이 다릅니다.
- **관측 구분**: `pg_locks.locktype`에는 relation/page/tuple/transactionid/virtualxid/advisory 등 lock 대상이 보이고, `granted`와 `pg_stat_activity.wait_event`로 대기 상태를 함께 봅니다. 행 잠금은 보통 튜플에 저장되므로 모든 row lock이 `pg_locks`의 tuple 행으로 나타나는 것은 아니며, 대기 관계는 `pg_blocking_pids()`와 함께 확인합니다. PostgreSQL 내부 `LWLock` wait는 SQL table/row lock과 다른 동기화 계층입니다.
- **실무 제어**: deadlock 감지 뒤 transaction retry, 동일 순서로 여러 row 획득, `lock_timeout`, `deadlock_timeout`, 작업 queue의 `FOR UPDATE SKIP LOCKED`, 필요한 최소 범위만 잠그기. advisory lock은 DB가 사용 규칙을 강제하지 않습니다.

## 특히 구분할 것

- 정규형을 외워 표에 붙이는 것으로 끝내지 않습니다. 업무 규칙에서 함수 종속성과 후보키를 도출하고, 갱신 이상·join 비용·무결성 보장을 비교합니다. 의도적인 비정규화는 측정한 이유와 유지 전략이 있을 때 다룹니다. Rochester 자료는 2NF–BCNF 기초이며, 4NF/5NF는 별도 정규화 원문을 추가해 학습합니다.
- isolation level 이름만으로 실행 결과를 단정하지 않습니다. statement snapshot, transaction snapshot, predicate dependency, serialization failure와 재시도 정책을 세션 실험과 원문으로 각각 확인합니다.
- PostgreSQL의 table lock과 row lock은 다른 계층입니다. 기본 `SELECT`는 보통 table-level `ACCESS SHARE`를 잡으며, 이것을 막는 table lock과 `SELECT ... FOR UPDATE` row lock을 혼동하지 않습니다. 명령에 따라 더 강한 DDL lock을 잡을 수 있습니다.
- `work_mem`은 서버 전체나 연결 하나의 고정 메모리 상한이 아닙니다. plan의 여러 sort/hash 작업·parallel worker에서 소비될 수 있으므로 `max_connections`와 함께 부하를 고려합니다. `shared_buffers`, OS cache, backend memory context, RSS도 서로 같은 숫자가 아닙니다.
- MVCC는 오래된 tuple version을 즉시 모든 경우에 제거하지 않으므로 vacuum·autovacuum·freeze가 성능뿐 아니라 xid wraparound 안전성과 이어집니다.
- PostgreSQL의 connection-per-backend 모델에서 연결 수는 process와 메모리 비용에 영향을 줍니다. 애플리케이션 connection pool은 PostgreSQL 내부 transaction pool과 같은 것이 아니며, pooling 방식의 session semantics를 확인합니다.
- `EXPLAIN ANALYZE`는 쿼리를 실제 실행합니다. 쓰기 문장은 격리 환경에서만 실행하거나 rollback 계획을 먼저 둡니다.
- 백업·복구는 `pg_dump`/`pg_restore`와 base backup + WAL archive/PITR를 구분하고, RPO/RTO·restore drill을 운영 목표로 둡니다. PostGIS·`pg_trgm`·`pgvector` 같은 extension은 core와 설치/버전 의존성을 분리합니다.

## 비교 확장

- JVM/CPython의 heap·GC와 PostgreSQL의 shared buffers·backend memory context·MVCC tuple 회수는 같은 메모리 관리 문제로 뭉뚱그리지 않습니다.
- [[valkey-map|Valkey-map]]과 비교할 때 영속성, transaction semantics, query model, consistency/failover 목표를 각각 따로 비교합니다.