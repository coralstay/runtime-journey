---
type: quest
id: Q19
status: todo
runtimes: [postgresql]
---
# Q19 PostgreSQL 질의 계획과 운영 진단

> [[00-START-HERE|시작 안내]] · [[Q14-postgresql-modeling-and-concurrency|Q14 모델링과 동시성]] · [[postgresql-map|PostgreSQL 학습 지도]]

## 왜

실무 질의가 느릴 때 SQL 문장만 보거나 인덱스를 무작정 추가하는 것으로는 충분하지 않습니다. PostgreSQL planner는 통계·선택도·비용 추정과 사용 가능한 access path를 바탕으로 계획을 고릅니다. 운영 진단에서는 plan과 실제 행 수·buffer 관찰, MVCC에 따른 dead tuple, 세션 상태와 복구 절차를 하나의 증거 흐름으로 다룹니다.

이 실험은 PostgreSQL 19의 네트워크 없는 Q14 일회용 컨테이너에서만 합니다. `EXPLAIN ANALYZE`는 질의를 실제 실행하므로 이 카드의 쓰기·부하 작업을 운영 DB에서 실행하지 않습니다.

## 읽을 곳

- [PostgreSQL 19: Using `EXPLAIN`](https://www.postgresql.org/docs/19/using-explain.html) · [Planner Statistics](https://www.postgresql.org/docs/19/planner-stats.html)
- [Indexes](https://www.postgresql.org/docs/19/indexes.html) · [Index Types](https://www.postgresql.org/docs/19/indexes-types.html)
- [Routine Vacuuming](https://www.postgresql.org/docs/19/routine-vacuuming.html) · [Monitoring Database Activity](https://www.postgresql.org/docs/19/monitoring-stats.html)
- [Backup and Restore](https://www.postgresql.org/docs/19/backup.html) · [`pg_dump`](https://www.postgresql.org/docs/19/app-pgdump.html) · [`pg_restore`](https://www.postgresql.org/docs/19/app-pgrestore.html)
- [Resource Consumption](https://www.postgresql.org/docs/19/runtime-config-resource.html) — `work_mem`은 전체 서버의 단일 상한으로 취급하지 않습니다.

## 예측 먼저

저장소 밖의 개인 비공개 보관함에 `Q19 가설`을 만들고, 각 명령 묶음 실행 전에 현재 질문의 예측과 근거를 기록합니다.

| PostgreSQL 1 | 이 표본 테이블에서 조건의 선택도와 `ORDER BY`·`LIMIT`은 추정 행 수와 plan에 어떻게 반영될까? | |
| PostgreSQL 2 | 복합 B-tree index를 추가한 뒤 추정 행 수·실제 행 수·buffer 관찰은 어떻게 달라질까? index scan이 반드시 선택될까? | |
| PostgreSQL 3 | UPDATE 뒤 tuple·통계·물리 파일 크기에 대해 무엇을 관찰할 수 있을까? `VACUUM (ANALYZE)`와 `VACUUM FULL`은 같은 운영 위험일까? | |
| PostgreSQL 4 | 세션 대기·blocking PID 관찰은 query plan과 어떤 다른 문제를 설명할까? | |
| PostgreSQL 5 | 같은 컨테이너 안의 custom-format `pg_dump`와 `pg_restore`가 검증하는 복구 범위는 어디까지일까? | |

## 준비 — Q14의 격리 서버 사용

Q14의 `--network none` 일회용 PostgreSQL 19 컨테이너를 새로 시작하고, Q14에서 확인한 **새 컨테이너 ID만** 사용합니다. 이 카드의 SQL은 해당 컨테이너 안의 `journey` 데이터베이스에 별도 `q19` schema를 만듭니다. 명령이 실패하거나 컨테이너 ID가 비어 있으면 중단하고, 이름 충돌이 있으면 기존 컨테이너를 지우지 말고 다른 이름을 선택합니다. 포트·host volume/bind mount를 추가하지 않습니다.

한 `psql` 세션이면 이 카드의 실험을 수행할 수 있습니다. Q14의 두 세션 lock 실험을 다시 하려면 그 카드의 세션 절차를 따릅니다.

Q14에서 출력된 새 컨테이너 ID를 `RJ_POSTGRESQL`에 지정한 뒤, 저장소 루트의 터미널에서 접속합니다.

```bash
RJ_POSTGRESQL=replace_with_container_id # Q14에서 확인한 새 컨테이너 ID로 바꾼 뒤 실행
docker exec -it "$RJ_POSTGRESQL" psql -U postgres -d journey
```

## 실험 A — 통계·선택도·실행 계획

아래 DDL/DML을 입력하기 전에 데이터 분포와 선택 조건이 얼마나 많은 행을 고를지, planner가 어떤 후보 경로를 가질지 예측합니다. `created_at`은 모두 생성된 표본 데이터이며 실제 사용자 자료가 아닙니다.

```sql
SET statement_timeout = '30s';

CREATE SCHEMA q19;
CREATE TABLE q19.event_log (
    id bigint PRIMARY KEY,
    account_id integer NOT NULL,
    created_at timestamptz NOT NULL,
    payload text NOT NULL
);

INSERT INTO q19.event_log (id, account_id, created_at, payload)
SELECT g,
       (g % 1000)::integer,
       timestamptz '2026-01-01 00:00:00+00' + g * interval '1 minute',
       repeat('x', 100)
FROM generate_series(1, 100000) AS g;

ANALYZE q19.event_log;
```

질의를 실행하기 전에 plan을 먼저 확인하고, 그다음 `ANALYZE` 옵션으로 실제 실행과 buffer 접근을 기록합니다.

```sql
EXPLAIN (COSTS, VERBOSE)
SELECT id, created_at
FROM q19.event_log
WHERE account_id = 42
  AND created_at >= timestamptz '2026-03-01 00:00:00+00'
ORDER BY created_at DESC
LIMIT 50;

EXPLAIN (ANALYZE, BUFFERS, TIMING OFF)
SELECT id, created_at
FROM q19.event_log
WHERE account_id = 42
  AND created_at >= timestamptz '2026-03-01 00:00:00+00'
ORDER BY created_at DESC
LIMIT 50;
```

plan node별 estimated rows와 actual rows, loops, buffers, sort 유무를 기록합니다. `EXPLAIN ANALYZE`는 실제 질의를 수행합니다. 이번 SELECT는 읽기 전용이지만 같은 옵션을 쓰기 질의에 적용하면 변경도 실제 발생하므로 별도 격리·rollback 계획이 필요합니다.

## 실험 B — 복합 index와 planner 선택

한 번에 하나만 바꾸고 매번 `ANALYZE` 및 같은 질의의 계획을 비교합니다.

```sql
CREATE INDEX event_log_account_created_idx
    ON q19.event_log (account_id, created_at DESC);
ANALYZE q19.event_log;
```

실험 A의 두 `EXPLAIN` 질의를 다시 실행합니다. index가 생긴 사실만으로 planner가 반드시 쓰리라고 가정하지 않습니다. 테이블 크기, 선택도, 통계, 정렬·LIMIT, 비용 설정과 실제 buffer 관찰로 판단합니다. 그다음 아래 대조 실험을 예측한 뒤 실행합니다.

```sql
DROP INDEX q19.event_log_account_created_idx;
ANALYZE q19.event_log;
```

`enable_seqscan` 같은 planner 설정을 바꿔 plan을 억지로 고르지 않습니다. 운영에서는 plan 변화만 보고 성능이 좋아졌다고 결론 내리지 말고, representative workload, 반복 측정, latency 분포, I/O와 동시 부하를 함께 설계합니다.

## 실험 C — MVCC, 통계, vacuum 관찰

업데이트가 기존 tuple version과 통계에 줄 영향을 먼저 예상하고, 전용 schema에서만 실행합니다.

```sql
UPDATE q19.event_log
SET payload = payload || 'y'
WHERE id % 10 = 0;

SELECT n_live_tup, n_dead_tup, last_analyze, last_autoanalyze,
       last_vacuum, last_autovacuum
FROM pg_stat_user_tables
WHERE relid = 'q19.event_log'::regclass;

SELECT pg_size_pretty(pg_relation_size('q19.event_log')) AS heap_size,
       pg_size_pretty(pg_total_relation_size('q19.event_log')) AS total_size;

VACUUM (ANALYZE) q19.event_log;
```

쿼리를 다시 실행해 전후 관찰을 기록합니다. `pg_stat_user_tables` 수치는 통계 관찰이며 즉시 일관된 정확한 tuple 계수로 단정하지 않습니다. 일반 `VACUUM`과 `VACUUM FULL`의 lock·공간·파일 재작성 차이는 원문에서 확인하고, 이 실험에서 `VACUUM FULL`은 실행하지 않습니다.

## 실험 D — 세션 진단과 논리 백업 복원

Q14와 같이 `pg_stat_activity` 및 `pg_blocking_pids()`로 현재 세션을 관찰할 수 있습니다. 실행 중 질의·대기 이벤트·차단 관계는 성능 병목의 서로 다른 가설을 구분하는 단서이며, 화면 한 번의 조회는 전체 incident timeline이 아닙니다.

SQL 실험을 마치면 `psql`에서 `\q`를 입력해 IntelliJ 터미널 shell로 돌아옵니다. 같은 격리 컨테이너에서 `journey` 데이터베이스의 logical dump를 만들고 별도 빈 데이터베이스에 복원합니다. 아래 backup file은 **컨테이너 내부 임시 경로**에만 둡니다.

```bash
docker exec "$RJ_POSTGRESQL" pg_dump -U postgres -d journey -Fc -f /tmp/rj-q19.dump
docker exec "$RJ_POSTGRESQL" createdb -U postgres journey_restore
docker exec "$RJ_POSTGRESQL" pg_restore -U postgres -d journey_restore /tmp/rj-q19.dump
```

복원 전후의 schema 목록과 선택한 행 수를 직접 비교합니다. database 이름이 이미 있거나 명령이 실패하면 중단하고 충돌을 조사합니다. 운영 backup의 보관·권한·암호화·off-host 복사·WAL archive·PITR·RPO/RTO를 이 한 컨테이너 실험으로 검증했다고 볼 수 없습니다.

## 실무 진단 순서로 정리

문제를 받았을 때의 첫 조사 기록을 개인 노트에 작성합니다.

1. 증상과 시간 범위를 구체화하고, 영향을 받는 query·세션·사용자를 확인합니다.
2. `pg_stat_activity`, wait event, blocking PID와 실행 계획을 따로 수집해 서로 다른 병목 가설을 만듭니다.
3. 실제 행 수와 추정치, 통계 시각, buffer/I/O, index 유지 비용, connection 수와 memory 설정을 비교합니다.
4. 격리 환경에서 한 변수만 바꾸어 재현하고, 안전한 rollback·retry·관측 기준을 기록합니다.
5. backup restore drill은 별도의 복구 목표·복사본·시간 측정과 함께 설계합니다. SQL 결과 한 번으로 복구 가능성을 선언하지 않습니다.

WAL archive 기반 PITR은 [[Q21-postgresql-pitr|Q21 PostgreSQL PITR]], streaming replication·수동 promote는 [[Q22-postgresql-streaming-replication-failover|Q22 PostgreSQL failover]]에서 각각 분리해 실험합니다.
구·신 앱과 schema가 공존하는 migration은 [[Q26-database-migration|Q26]]에서, PostgreSQL 역할·최소 권한은 [[Q29-postgresql-least-privilege|Q29]]에서 확인합니다.

## 완료 조건

- [ ] plan estimate와 실제 관찰을 구분하고 index 선택을 설명함
- [ ] UPDATE·dead tuple·통계·VACUUM의 관계와 `VACUUM FULL`의 위험을 설명함
- [ ] 세션 진단과 query plan을 서로 다른 증거로 기록함
- [ ] custom dump를 새 DB에 restore하고, 이 실험이 검증하지 않은 백업 범위를 명시함