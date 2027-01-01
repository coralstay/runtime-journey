---
type: quest
id: Q14
status: todo
runtimes: [postgresql]
---
# Q14 PostgreSQL 모델링과 동시성

> [[00-START-HERE|Home]] · [[postgresql-map|PostgreSQL-map]] · 데이터베이스 실험은 `make q` 대상이 아닙니다.

## 왜
PostgreSQL은 SQL 질의를 처리하는 관계형 DBMS이자 client/server 구조의 데이터베이스 서버입니다. backend process, 공유 메모리, 저장 파일과 WAL을 사용합니다. 먼저 표의 모델과 제약을 세우고, 서로 다른 세션에서 관찰해 정규화·MVCC·락에 대한 내 mental model을 시험합니다. 이 한 카드가 PostgreSQL 전체 구조나 모든 정규형·락 모드를 다루지는 않습니다.

## 읽을 곳
- 관계형 모델과 함수 종속성: [University of Rochester, Database Design: Normalization](https://www.cs.rochester.edu/courses/261/spring2018/lectures/l12.pdf)
- 제약: [PostgreSQL 19 §5.5 Constraints](https://www.postgresql.org/docs/19/ddl-constraints.html)
- 동시성·격리: [PostgreSQL 19 §13.2 Transaction Isolation](https://www.postgresql.org/docs/19/transaction-iso.html)
- 락: [§13.3 Explicit Locking](https://www.postgresql.org/docs/19/explicit-locking.html), [`pg_locks` view](https://www.postgresql.org/docs/19/view-pg-locks.html)
- 세션 진단: [§9.28 System Information Functions and Operators](https://www.postgresql.org/docs/19/functions-info.html) (`pg_blocking_pids()`)

## 예측 먼저
저장소 밖의 개인 비공개 보관함에 `Q14 가설`을 만들고, 원문을 읽기 전에 모델과 예측을 씁니다. 이 카드와 표는 공개 기준본이며 개인 예측·실제 결과를 저장소에 추가하지 않습니다.

| H | 묻는 것 | 내 예측 / 근거 |
|---|---|---|
| PostgreSQL 1 | 예약 데이터의 함수 종속성은 무엇이며, 한 표에 반복 저장하면 어떤 삽입·갱신·삭제 이상이 생길까? | |
| PostgreSQL 2 | 같은 트랜잭션이 두 번 읽는 사이 다른 세션이 커밋하면 `READ COMMITTED`와 `REPEATABLE READ`에서 관찰이 어떻게 달라질까? | |
| PostgreSQL 3 | 한 세션이 `SELECT ... FOR UPDATE`를 유지할 때 다른 세션의 읽기·수정은 어떻게 되는가? 대기 세션·차단 세션을 `pg_stat_activity`와 `pg_blocking_pids()`로 어떻게 확인할까? | |
| PostgreSQL 4 | `NOWAIT`, `SKIP LOCKED`, `SERIALIZABLE`은 대기·오류·재시도에 어떤 차이를 만들까? | |

### 더 생각해 볼 질문
- PostgreSQL 1에서 같은 예약 사실을 다른 행에 다시 입력하지 못하게 하려면 어떤 업무 규칙과 제약이 필요할까? 분해 전후 표에서 허용·거부되는 입력을 예측하고 [§5.5 Constraints](https://www.postgresql.org/docs/19/ddl-constraints.html)와 비교합니다.
- PostgreSQL 2에서 세션 B의 커밋 전후에 A가 다시 읽으면 어떻게 달라질까? 격리 수준별 결과를 예측하고 [§13.2 Transaction Isolation](https://www.postgresql.org/docs/19/transaction-iso.html)과 대조합니다.
- PostgreSQL 3에서 A가 행을 잠근 동안 B의 일반 조회와 수정은 각각 어떻게 될까? 세션 C에서 대기 상태와 차단 PID도 살펴봅니다. [§13.3.2 Row-Level Locks](https://www.postgresql.org/docs/19/explicit-locking.html#LOCKING-ROWS)를 참고합니다.
- PostgreSQL 4에서 서로 다른 당직 행을 변경해도 업무 규칙이 유지될까? 각 세션의 명령·커밋 결과와 최종 행을 따로 기록하고 [§13.2.3 Serializable](https://www.postgresql.org/docs/19/transaction-iso.html#XACT-SERIALIZABLE)을 확인합니다.

## 따라 하며 생각하기

실험을 시작하기 전에 아래 기록 틀을 개인 보관함의 `Q14 가설`에 옮깁니다. 각 실행 직전에 **그 단계에 해당하는 예측만** 적고, 관찰 후 실제 결과와 근거를 기록합니다. 이 카드의 질문은 모델을 연습할 표본이며, 모든 정규화·격리 수준·락 모드를 다루지는 않습니다. `make notes`는 저장소 밖의 이 기록을 검사하지 않습니다.

| 실험 | 먼저 적을 내 예측·근거 | 관찰 후 기록할 실제·조건 |
|---|---|---|
| A: 제약 전후 | 어떤 사실을 중복 저장하고 어떤 입력이 허용될지 | 사용한 제약과 성공·오류 메시지 |
| B: snapshot/row lock | 세션 A·B의 다음 읽기·수정이 어떻게 될지 | 격리 수준, 명령 순서, 결과, 대기 상태 |
| C: SERIALIZABLE | 두 트랜잭션의 commit/abort와 업무 규칙이 유지될지 | 각 세션 결과와 최종 행 |

새 SQL을 만들거나 명령 순서를 바꾸기 전에 예측을 기록합니다. 오류가 나오면 먼저 SQL 문법·세션 상태·트랜잭션이 열린 상태인지 확인하고, 정상 실행된 값 차이만 모델에 대한 증거로 판정합니다.

## 격리 실험 서버 준비

포트를 열지 않고 네트워크가 없는 일회용 컨테이너에 `docker exec`로 접속합니다. host volume/bind mount를 연결하지 않으며 `--rm`이 컨테이너 제거 때 익명 볼륨도 정리합니다. 암호는 이 학습 컨테이너에서만 쓰며 운영 환경에 재사용하지 않습니다. 이미 같은 컨테이너 이름이 있으면 기존 것을 지우지 말고 다른 이름을 고릅니다.

```bash
RJ_POSTGRESQL=$(docker run --rm --network none --name rj-postgres-q14 \
  -e POSTGRES_PASSWORD=journey-only \
  -e POSTGRES_DB=journey \
  -d postgres:19-alpine)
```

명령이 실패하거나 `RJ_POSTGRESQL`이 비어 있으면 **중단**합니다. 기존 컨테이너에 접속·중지하지 말고 이름 충돌 등을 해결한 뒤 다시 시작하세요. 성공했다면 `printf '%s\n' "$RJ_POSTGRESQL"`로 새 컨테이너 ID를 확인하고, 아래 명령과 정리에 **그 ID만** 사용합니다. 다른 터미널에서는 확인한 ID를 `RJ_POSTGRESQL`에 다시 지정하세요.

초기화 중 `pg_isready`가 잠시 준비 완료를 보고할 수 있습니다. `docker logs "$RJ_POSTGRESQL"`에서 `PostgreSQL init process complete` 이후 최종 서버가 올라온 것을 확인하고 다음 명령을 실행합니다.

```bash
docker exec "$RJ_POSTGRESQL" pg_isready -U postgres -d journey
docker exec -it "$RJ_POSTGRESQL" psql -U postgres -d journey
```

준비된 `psql`에서 학습용 스키마와 작은 샘플을 만듭니다.

```sql
CREATE SCHEMA q14;

CREATE TABLE q14.booking_draft (
    booking_id bigint PRIMARY KEY,
    guest_email text NOT NULL,
    guest_name text NOT NULL,
    room_code text NOT NULL,
    room_name text NOT NULL,
    starts_on date NOT NULL,
    ends_on date NOT NULL
);

INSERT INTO q14.booking_draft VALUES
    (1, 'ada@example.test', 'Ada', 'R-1', 'Cedar', DATE '2027-02-01', DATE '2027-02-03'),
    (2, 'ada@example.test', 'Ada', 'R-2', 'Birch', DATE '2027-02-03', DATE '2027-02-04');

CREATE TABLE q14.counter (
    id integer PRIMARY KEY,
    value integer NOT NULL CHECK (value >= 0)
);
INSERT INTO q14.counter VALUES (1, 0);

CREATE TABLE q14.on_call (
    doctor_id integer PRIMARY KEY,
    on_call boolean NOT NULL
);
INSERT INTO q14.on_call VALUES (1, true), (2, true);
```

## 실험 A — 모델과 제약

1. `booking_draft`의 속성과 반복되는 사실을 보고, 업무 규칙으로 확인해야 할 함수 종속성을 적습니다. 이메일·방 코드가 유일하다고 **가정하지 말고** 어떤 제약을 둘지 근거를 씁니다.
2. 1NF, 2NF, 3NF, BCNF에서 각각 검토할 점을 구분하고, 후보키와 분해 후 필요한 `PRIMARY KEY`, `UNIQUE`, `FOREIGN KEY`, `CHECK`를 직접 설계합니다. 정규화는 PostgreSQL에 켜는 스위치가 아니라 관계형 설계 기준입니다.
3. 일부러 중복 사실을 바꾸거나 제거하는 조작을 고안하되, 이 격리 스키마에서만 수행합니다. 어떤 이상을 실험하는지와 제약의 역할을 먼저 예측합니다.

## 실험 B — 서로 다른 세션의 snapshot과 row lock

세 개의 터미널에서 각각 `RJ_POSTGRESQL`에 위에서 확인한 새 컨테이너 ID를 지정한 뒤 `docker exec -it "$RJ_POSTGRESQL" psql -U postgres -d journey`로 세션 A·B·C를 엽니다. A·B는 실험에, C는 대기 상태 관찰에 사용합니다.

1. 세션 A에서 `BEGIN ISOLATION LEVEL READ COMMITTED;`를 시작하고 `q14.counter`의 행을 읽습니다.
2. 세션 B에서 같은 행의 `value`를 증가시키고 커밋합니다.
3. 세션 A에서 다시 읽고 커밋합니다. 같은 절차를 `REPEATABLE READ`로 바꾸어 관찰합니다. 결과는 예상한 뒤에만 씁니다.
4. 새 절차에서 세션 A가 `BEGIN;` 후 해당 행에 `SELECT ... FOR UPDATE`를 실행합니다. 세션 B에서 먼저 일반 조회를 한 뒤 같은 행을 수정해 대기 여부를 관찰하고, 세션 C에서 아래 두 뷰를 확인합니다.

```sql
SELECT pid, state, wait_event_type, wait_event,
       pg_blocking_pids(pid) AS blocked_by
FROM pg_stat_activity
WHERE datname = current_database();

SELECT l.pid, l.locktype, l.mode, l.granted,
       l.relation::regclass, l.page, l.tuple, l.transactionid
FROM pg_locks AS l
WHERE l.pid IN (
    SELECT pid FROM pg_stat_activity WHERE datname = current_database()
);
```

`locktype = 'relation'`인 `pg_locks` 행은 relation-level lock을 나타냅니다. `relation` 열이 채워져 있다는 사실만으로 relation-level lock이라고 단정하지 않습니다. PostgreSQL은 보통 행 잠금 정보를 튜플에 저장하므로 row lock은 대개 이 뷰에 나타나지 않으며, 행 잠금을 기다리는 backend는 흔히 상대 트랜잭션의 `transactionid` lock을 기다리는 것으로 나타납니다. `pg_blocking_pids()`와 `pg_stat_activity`를 함께 보고, 잠금 시스템 뷰는 짧은 순간의 관찰이며 일관된 전체 스냅샷이 아닐 수 있음을 기억합니다. 근거: PostgreSQL 19 [Explicit Locking](https://www.postgresql.org/docs/19/explicit-locking.html), [`pg_locks`](https://www.postgresql.org/docs/19/view-pg-locks.html), [System Information Functions](https://www.postgresql.org/docs/19/functions-info.html).

5. 세션 A를 커밋한 뒤 B의 상태를 관찰합니다. 다음 회차에는 `FOR NO KEY UPDATE`, `FOR SHARE`, `FOR KEY SHARE`, `NOWAIT`, `SKIP LOCKED`를 한 번에 하나씩 바꾸고 비교합니다. 각 경우 직전 트랜잭션을 끝내고 실험합니다.

## 실험 C — 격리 수준과 재시도

업무 규칙을 “당직 의사가 최소 한 명은 남아야 한다”로 둡니다. 두 세션에서 같은 순서를 먼저 `READ COMMITTED`, 다음에는 `SERIALIZABLE`로 반복합니다.

1. 세션 A와 B가 각각 트랜잭션을 시작하고 `SELECT count(*) FROM q14.on_call WHERE on_call;`를 실행합니다.
2. A는 `doctor_id = 1`, B는 `doctor_id = 2` 행을 각각 `on_call = false`로 바꿉니다. 서로 다른 행을 바꾸므로 한쪽만 잠그는 모델이 맞는지 예측합니다.
3. A를 커밋한 뒤 B를 커밋하고, 남은 당직 인원을 확인합니다. 두 격리 수준에서 commit/abort와 업무 규칙이 어떻게 달라질지 예측 후 관찰합니다.
4. 격리 수준별 실험 사이에는 `UPDATE q14.on_call SET on_call = true;`로 시작 상태를 복구하고 트랜잭션을 끝냅니다.

정상 커밋·대기·serialization failure 중 무엇을 관찰할지 먼저 예측하고, 애플리케이션이 실패 시 트랜잭션 전체를 재시도할 근거를 원문에서 찾습니다. 잠금을 오래 잡아 두지 말고 실험 후 모든 트랜잭션을 `COMMIT` 또는 `ROLLBACK`합니다.

## 판정 뒤 넓히기

예약 표는 함수 종속성·키·제약과 갱신 이상을 토론하기 위한 작은 사례입니다. 실제 정규화는 업무 규칙에서 종속성을 도출해야 하며, 이 표만으로 모든 정규형이나 실무 모델링을 배웠다고 볼 수 없습니다. 같은 방식으로 두 세션의 예는 MVCC와 일부 락 경합만 보여 줍니다.

- table lock의 8개 모드와 충돌표, row lock의 4개 모드, advisory lock, predicate lock/SSI, deadlock과 일관된 획득 순서를 [[postgresql-map|PostgreSQL-map]]에서 이어 읽습니다.
- planner·인덱스·dead tuple·VACUUM·logical dump/restore의 제한된 운영 실험은 [[Q19-postgresql-query-plans-and-operations|Q19 PostgreSQL 질의 계획과 운영 진단]]에서 진행합니다.
- 통과한 한 예측도 다른 isolation level, 두 행의 반대 순서 갱신, `NULL`/복합 키로 비틀어 재검증합니다.
- 관찰을 JVM·CPython의 프로세스/스레드 메모리 모델과 혼동하지 말고, PostgreSQL의 세션·backend·snapshot 모델로 다시 설명합니다.

## 정리

컨테이너는 다음으로 중지합니다. `--rm`과 볼륨 미지정 때문에 컨테이너와 그 안의 실험 데이터가 제거됩니다.

```bash
docker stop "$RJ_POSTGRESQL"
```