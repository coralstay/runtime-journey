---
type: quest
id: Q29
status: todo
runtimes: [postgresql, security]
---
# Q29 PostgreSQL 역할·최소 권한·접근 실패

> [[00-START-HERE|시작 안내]] · [[Q14-postgresql-modeling-and-concurrency|Q14 모델링과 동시성]] · [[Q26-database-migration|Q26 스키마 변경과 호환성]] · [[postgresql-map|PostgreSQL 학습 지도]]

## 왜

인증(authentication)은 누구인지 확인하고, 인가(authorization)는 그 주체가 무엇을 할 수 있는지 결정합니다. 애플리케이션을 superuser로 실행하면 단순한 취약점·오설정도 전체 데이터베이스 권한으로 확대됩니다. 최소 권한은 애플리케이션 역할, 마이그레이션 역할, 운영 역할을 분리하고 필요한 객체·작업만 허용합니다.

이 실험은 `--network none`인 새 PostgreSQL 컨테이너에서 역할과 권한을 관찰합니다. 암호나 secret을 만들거나 저장소·shell history에 붙여넣지 않습니다. Docker 내부 local socket trust는 이 일회용 실험을 단순화하기 위한 설정이며 네트워크 인증을 학습시키거나 안전한 운영 설정을 뜻하지 않습니다.

## 읽을 곳

- [PostgreSQL 19 §22.1 Database Roles](https://www.postgresql.org/docs/19/user-manag.html): role과 login
- [PostgreSQL 19 §5.8 Privileges](https://www.postgresql.org/docs/19/ddl-priv.html): 객체 권한·기본 권한
- [PostgreSQL 19 §21.1 The `pg_hba.conf` File](https://www.postgresql.org/docs/19/auth-pg-hba-conf.html): 접속 허용 규칙
- [OWASP: Database Security Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Database_Security_Cheat_Sheet.html): 계정 분리·최소 권한·secret 관리

## 예측 먼저

개인 보관함에 `Q29 가설`을 만들고 권한 변경 전에 질문 하나씩 예측합니다.

| 보안 질문 | 내 예측과 근거 |
|---|---|
| 1. `LOGIN` 가능 여부와 `SELECT` 권한은 각각 어떤 문제를 제어할까? | |
| 2. schema `USAGE`와 table `SELECT` 중 하나만 주면 조회가 될까? | |
| 3. 읽기 전용 role이 `INSERT`, `UPDATE`, `DELETE`, DDL을 각각 수행할 수 있을까? | |
| 4. 새 테이블을 만든 뒤 기존 `GRANT`만으로 새 객체 권한도 자동 부여될까? | |
| 5. 프로세스 환경변수에 secret을 둔다고 모든 노출 위험이 없어질까? | |

## 준비 — network 없는 일회용 데이터베이스

Q26과 별도로 새 컨테이너를 만듭니다. 기존 이름이 충돌하면 기존 자원을 재사용·삭제하지 않고 새 suffix를 정합니다.

```bash
RJ_Q29_NAME="rj-postgres-q29-$(date +%s)"
RJ_Q29_ID=$(docker run --network none --name "$RJ_Q29_NAME" -d \
  -e POSTGRES_HOST_AUTH_METHOD=trust postgres:19-alpine) || { printf 'container start failed; stop here\n' >&2; exit 1; }
test -n "$RJ_Q29_ID" || { printf 'container id is empty; stop here\n' >&2; exit 1; }
printf 'container id=%s\n' "$RJ_Q29_ID"
docker inspect --format 'id={{.Id}} network={{.HostConfig.NetworkMode}} ports={{json .HostConfig.PortBindings}}' "$RJ_Q29_ID"
```

ID가 비거나 network가 `none`이 아니면 멈춥니다. PostgreSQL 이미지가 선언한 익명 data volume은 이 새 컨테이너 전용이며 host 경로나 기존 데이터를 연결하지 않습니다. 아래 정리에서 이 컨테이너 ID와 함께 `-v`를 사용하면 해당 익명 volume만 제거됩니다. readiness 확인 후에만 접속합니다.

```bash
for attempt in $(seq 1 30); do
  if docker exec "$RJ_Q29_ID" pg_isready -h 127.0.0.1 -U postgres -d postgres >/dev/null 2>&1; then break; fi
  sleep 1
done
docker exec "$RJ_Q29_ID" pg_isready -h 127.0.0.1 -U postgres -d postgres
```

## 실험 A — 역할 책임 분리

아래 SQL은 disposable database의 역할만 만듭니다. 운영 계정·암호·실제 사용자 정보를 입력하지 마세요.

```bash
docker exec -it "$RJ_Q29_ID" psql -U postgres -d postgres
```

```sql
CREATE ROLE q29_owner NOLOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE;
CREATE ROLE q29_reader LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE;
CREATE ROLE q29_writer LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE;
CREATE ROLE q29_schema_only LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE;
CREATE ROLE q29_table_without_schema LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE;
CREATE DATABASE q29 OWNER q29_owner;
```

새 database에 접속한 뒤 합성 표와 권한을 설정합니다. owner 권한은 객체 관리에, reader와 writer는 애플리케이션 작업에만 배정합니다.

```psql
\q
```

```bash
docker exec -it "$RJ_Q29_ID" psql -U postgres -d q29
```

```sql
CREATE SCHEMA app AUTHORIZATION q29_owner;
SET ROLE q29_owner;
CREATE TABLE app.events (
    event_id integer PRIMARY KEY,
    event_name text NOT NULL
);
INSERT INTO app.events VALUES (1, 'synthetic');
RESET ROLE;
REVOKE CONNECT ON DATABASE q29 FROM PUBLIC;
GRANT CONNECT ON DATABASE q29 TO q29_reader, q29_writer, q29_schema_only, q29_table_without_schema;
GRANT USAGE ON SCHEMA app TO q29_reader, q29_writer, q29_schema_only;
GRANT SELECT ON app.events TO q29_reader, q29_table_without_schema;
GRANT SELECT, INSERT ON app.events TO q29_writer;
```

## 실험 B — 허용 작업과 거부 작업의 증거

관리자 세션을 종료한 뒤 각 app role로 접속해 `SELECT`를 시도합니다. `q29_schema_only`는 schema 접근만, `q29_table_without_schema`는 table 권한만 받았습니다. 각 명령을 한 번에 하나씩 실행하고 성공/실패와 SQLSTATE를 기록합니다. 의도한 권한 거부는 해당 `psql` 명령의 nonzero 종료 상태로 나타날 수 있으므로, 다른 명령과 `&&`로 묶지 말고 문법·접속 오류와 구분합니다.

```psql
\q
```

```bash
docker exec "$RJ_Q29_ID" psql -v VERBOSITY=verbose -U q29_reader -d q29 -c 'SELECT * FROM app.events;'
docker exec "$RJ_Q29_ID" psql -v VERBOSITY=verbose -U q29_owner -d q29 -c 'SELECT 1;'
docker exec "$RJ_Q29_ID" psql -v VERBOSITY=verbose -U q29_schema_only -d q29 -c 'SELECT * FROM app.events;'
docker exec "$RJ_Q29_ID" psql -v VERBOSITY=verbose -U q29_table_without_schema -d q29 -c 'SELECT * FROM app.events;'
docker exec "$RJ_Q29_ID" psql -v VERBOSITY=verbose -U q29_reader -d q29 -c "INSERT INTO app.events VALUES (2, 'synthetic');"
docker exec "$RJ_Q29_ID" psql -v VERBOSITY=verbose -U q29_reader -d q29 -c "UPDATE app.events SET event_name = 'changed' WHERE event_id = 1;"
docker exec "$RJ_Q29_ID" psql -v VERBOSITY=verbose -U q29_reader -d q29 -c 'DELETE FROM app.events WHERE event_id = 1;'
docker exec "$RJ_Q29_ID" psql -v VERBOSITY=verbose -U q29_reader -d q29 -c 'CREATE TABLE app.denied_probe (id integer);'
docker exec "$RJ_Q29_ID" psql -v VERBOSITY=verbose -U q29_writer -d q29 -c "INSERT INTO app.events VALUES (2, 'synthetic');"
docker exec "$RJ_Q29_ID" psql -v VERBOSITY=verbose -U q29_writer -d q29 -c 'UPDATE app.events SET event_name = event_name WHERE event_id = 1;'
docker exec "$RJ_Q29_ID" psql -v VERBOSITY=verbose -U q29_writer -d q29 -c 'DELETE FROM app.events WHERE event_id = 1;'
```

거부된 명령을 실패로 숨기지 않습니다. 권한 오류는 실험 결과이며, 접속·테스트 셋업 오류와 분리합니다. role membership, schema 권한, table 권한, database connect 권한의 차이를 [[postgresql-map|PostgreSQL 학습 지도]]와 PostgreSQL 원문에서 설명합니다.

## 권한 변경·secret 관리 질문

- 새 테이블을 만든 후 `ALTER DEFAULT PRIVILEGES`를 실험하려면 어느 role이 객체를 만들었는지 먼저 예측합니다. 기본 권한은 설정한 생성 role에 따라 적용되므로 잘못된 소유자 가정을 하지 않습니다.
- 운영 애플리케이션에서 `SUPERUSER`, `CREATEDB`, `CREATEROLE`, 불필요한 schema/sequence/function 권한을 제거하는 검토 항목을 작성합니다.
- secret은 이 공개 저장소, 카드, 명령 인자, shell history, screenshot, 개인 기록에 붙여넣지 않습니다. secret manager, rotation, 최소 범위, audit 방법은 조직의 기준을 확인합니다. 환경변수도 프로세스·진단 자료에서 노출될 수 있으므로 그 자체가 완전한 보호 수단은 아닙니다.
- 네트워크 인증·TLS·인증서·비밀 회전·감사로그·SQL injection·RLS와 cloud IAM은 이 단일 컨테이너 실험에서 검증하지 않습니다.

## 안전 종료와 완료 조건

새 컨테이너의 실제 ID를 확인한 뒤 이 카드가 만든 `RJ_Q29_ID`만 제거합니다.

```bash
docker inspect --format 'id={{.Id}} network={{.HostConfig.NetworkMode}}' "$RJ_Q29_ID"
docker rm -fv "$RJ_Q29_ID"
```

- [ ] 인증과 인가, login과 object 권한을 구분함
- [ ] read/write 역할의 최소 권한을 관찰하고 거부 근거를 설명함
- [ ] 객체 소유자와 default privilege의 관계를 조사함
- [ ] 실험의 trust 설정이 network 인증의 보안 훈련이 아님을 기록함
- [ ] 실제 secret·계정·데이터가 어떤 기록에도 들어가지 않았음을 확인함