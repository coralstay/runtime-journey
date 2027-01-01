---
type: quest
id: Q26
status: todo
runtimes: [postgresql, delivery]
---
# Q26 PostgreSQL 스키마 변경과 애플리케이션 호환성

> [[00-START-HERE|시작 안내]] · [[Q14-postgresql-modeling-and-concurrency|Q14 모델링과 동시성]] · [[Q19-postgresql-query-plans-and-operations|Q19 질의 계획과 운영]] · [[Q25-deployment-and-rollback|Q25 배포와 롤백]]

## 왜

애플리케이션과 데이터베이스 스키마는 배포 시점이 항상 같지 않습니다. 여러 애플리케이션 인스턴스가 서로 다른 버전으로 잠시 공존할 수 있으므로, 하나의 큰 변경 대신 **expand → migrate/backfill → contract** 순서로 호환성을 관리합니다. 이 카드의 PostgreSQL 변경은 작은 합성 테이블만 사용하며 production 테이블 크기·lock 시간·replication lag를 재현하지 않습니다.

데이터를 지우거나 이름을 바꾸는 `contract`는 코드 롤백과 다릅니다. 이전 앱이 더는 새 스키마를 사용하지 않는다는 증거, 백업·복구 경로, 승인 없이 destructive DDL을 production에 적용하지 않습니다.

## 읽을 곳

- [PostgreSQL 19: Modifying Tables](https://www.postgresql.org/docs/19/ddl-alter.html): `ALTER TABLE` 동작과 제약
- [PostgreSQL 19 §13.2 Transaction Isolation](https://www.postgresql.org/docs/19/transaction-iso.html): 동시 실행의 의미
- [PostgreSQL 19: Explicit Locking](https://www.postgresql.org/docs/19/explicit-locking.html): DDL·락을 판단할 때 확인할 부분
- [AWS Prescriptive Guidance: Expand and contract pattern](https://docs.aws.amazon.com/prescriptive-guidance/latest/modernization-data-persistence/expand-and-contract.html): 배포와 schema 변경을 단계화하는 패턴
- [[Q21-postgresql-pitr|Q21]]: PITR은 schema rollback을 자동으로 대체하지 않음

## 예측 먼저

개인 보관함에 `Q26 가설`을 만들고, 각 실험 전 현재 질문만 예측합니다.

| PostgreSQL / 배포 질문 | 내 예측과 근거 |
|---|---|
| 1. 기존 앱이 새 nullable column을 모를 때 insert/select는 어떻게 될까? | |
| 2. backfill이 아직 안 된 행에 `NOT NULL` 제약을 추가하면 어떤 전제 조건이 필요할까? | |
| 3. 새 앱 배포 후 애플리케이션만 구버전으로 돌릴 때 데이터는 어떤 상태일까? | |
| 4. 작은 실험에서 DDL이 성공했다는 사실이 큰 운영 테이블의 lock·지연을 보장할까? | |
| 5. 데이터 삭제가 포함된 contract 뒤에 안전한 복구를 위해 무엇이 남아 있어야 할까? | |

## 준비 — 포트·volume 없는 일회용 PostgreSQL

Docker에서 새 이름으로 PostgreSQL 19 컨테이너를 시작합니다. `--network none`을 사용하고 port publish, host volume, bind mount를 추가하지 않습니다. 이름 충돌 또는 실패가 발생하면 기존 컨테이너를 재사용·삭제하지 말고 멈춰 새 이름을 정합니다.

```bash
RJ_Q26_NAME="rj-postgres-q26-$(date +%s)"
RJ_Q26_ID=$(docker run --network none --name "$RJ_Q26_NAME" -d \
  -e POSTGRES_HOST_AUTH_METHOD=trust postgres:19-alpine) || { printf 'container start failed; stop here\n' >&2; exit 1; }
test -n "$RJ_Q26_ID" || { printf 'container id is empty; stop here\n' >&2; exit 1; }
printf 'container id=%s\n' "$RJ_Q26_ID"
docker inspect --format 'id={{.Id}} network={{.HostConfig.NetworkMode}} ports={{json .HostConfig.PortBindings}}' "$RJ_Q26_ID"
```

ID가 비어 있거나 network가 `none`이 아니면 더 진행하지 않습니다. PostgreSQL 이미지가 선언한 익명 데이터 volume은 이 새 컨테이너 전용이며 host 경로나 기존 데이터를 연결하지 않습니다. 아래 정리에서 새 컨테이너 ID와 함께 `-v`를 사용하면 그 컨테이너에 속한 익명 volume만 제거됩니다. readiness가 확인된 뒤에만 `docker exec`를 실행합니다.

```bash
for attempt in $(seq 1 30); do
  if docker exec "$RJ_Q26_ID" pg_isready -h 127.0.0.1 -U postgres -d postgres >/dev/null 2>&1; then break; fi
  sleep 1
done
docker exec "$RJ_Q26_ID" pg_isready -h 127.0.0.1 -U postgres -d postgres
docker exec -it "$RJ_Q26_ID" psql -U postgres -d postgres
```

## 실험 A — Expand: 구버전과 공존할 구조 추가

먼저 기존 앱이 `orders`에 쓰고 읽는 열을 모델링합니다. 아래 SQL을 직접 입력하고, DDL 실행 전 구버전 입력이 어떤 열을 생략하는지 예측합니다.

```sql
SET statement_timeout = '10s';
CREATE SCHEMA q26;
CREATE TABLE q26.orders (
    order_id integer PRIMARY KEY,
    amount_cents integer NOT NULL CHECK (amount_cents >= 0)
);
INSERT INTO q26.orders (order_id, amount_cents)
VALUES (1, 1200), (2, 2500), (3, 0);
```

신규 버전이 읽을 `status`를 우선 nullable로 추가합니다. 기존 앱 형태의 insert, 기존 행 조회, 신규 열 명시 insert를 각각 예측한 뒤 실행해 관찰합니다.

```sql
ALTER TABLE q26.orders ADD COLUMN status text;
INSERT INTO q26.orders (order_id, amount_cents) VALUES (4, 800);
INSERT INTO q26.orders (order_id, amount_cents, status) VALUES (5, 400, 'new');
SELECT order_id, amount_cents, status FROM q26.orders ORDER BY order_id;
```

## 실험 B — Backfill과 검증

기존 행 수, NULL 행 수, update 범위를 먼저 예측합니다. 이 표는 작아서 단일 update로 실험하지만 운영에서는 batch 크기·transaction 시간·lock·WAL·replica lag·재시작 가능성을 별도 설계해야 합니다.

```sql
UPDATE q26.orders SET status = 'new' WHERE status IS NULL;
SELECT count(*) AS rows, count(status) AS populated, count(*) FILTER (WHERE status IS NULL) AS missing
FROM q26.orders;
```

Backfill이 완료된 증거를 확인한 뒤 새 앱의 제약 강화 단계를 설계합니다. 새 앱과 구 앱이 공존하는 동안 기본값이 필요한지 예측하고 실행합니다.

```sql
ALTER TABLE q26.orders ALTER COLUMN status SET DEFAULT 'new';
INSERT INTO q26.orders (order_id, amount_cents) VALUES (6, 1000);
SELECT order_id, amount_cents, status FROM q26.orders ORDER BY order_id;
ALTER TABLE q26.orders ALTER COLUMN status SET NOT NULL;
```

이 순서는 큰 테이블에서 무중단이나 무락을 보장하지 않습니다. PostgreSQL 버전별 DDL 잠금과 validation 비용을 문서에서 확인합니다. 운영 변경은 짧은 statement/lock timeout, 관측, 중단 기준 및 검증된 롤백 계획이 있어야 합니다.

## 실험 C — Contract는 마지막이자 별도 결정

새 앱이 `status`를 사용하고, 구 앱 인스턴스·worker·batch job·reporting client가 더 이상 구 스키마를 전제하지 않는다는 증거가 무엇인지 먼저 적습니다. 이 카드의 destructive `DROP COLUMN`은 실행하지 않습니다. 작은 실험에서도 확장 단계로 돌아가 결과를 확인하고, contract를 적용할 조건과 recoverability를 원문에 근거해 설계합니다.

DB 세션에서 `\q`로 나간 후 이 카드에서 기록한 ID만 확인하고 해당 컨테이너를 제거합니다.

```bash
docker inspect --format 'id={{.Id}} network={{.HostConfig.NetworkMode}}' "$RJ_Q26_ID"
docker rm -fv "$RJ_Q26_ID"
```

ID가 비었거나 확인한 ID와 다르면 cleanup하지 않습니다. 오류가 난 기존 컨테이너를 이름으로 찾아 지우지 않습니다.

## 실무 적용 질문과 완료 조건

- 배포 중 구·신 앱이 동시에 실행될 때 각 버전의 read/write 계약은 무엇인가요?
- backfill을 중단·재실행해도 안전한가요? 진행률·누락 행·검증 방법은 무엇인가요?
- code rollback, schema rollback, restore 중 어느 선택이 안전하며, 각 선택의 data-loss 위험은 무엇인가요?
- [ ] expand/backfill/contract와 앱 롤백을 별개 단계로 설명함
- [ ] nullable/default/constraint가 구버전 호환성에 주는 영향을 관찰함
- [ ] 큰 테이블·lock·WAL·replica·중단/재시작에 대한 이 실험의 한계를 기록함
- [ ] destructive contract를 적용하기 전에 필요한 승인·증거·복구 경로를 나열함