---
type: quest
id: Q22
status: todo
runtimes: [postgresql]
---
# Q22 PostgreSQL streaming replication과 수동 failover

> [[00-START-HERE|시작 안내]] · [[Q14-postgresql-modeling-and-concurrency|Q14 모델링과 동시성]] · [[Q21-postgresql-pitr|Q21 PITR]] · [[postgresql-map|PostgreSQL 학습 지도]]

## 왜

PostgreSQL physical streaming replication은 primary의 WAL을 standby로 비동기 전송하는 기본 구성입니다. standby는 읽기 전용 recovery 상태로 동작하고, 운영자가 승격(promote)하면 새 primary가 됩니다. 자동 failover, client endpoint 전환, 원래 primary의 fencing·재구성은 replication protocol 하나가 대신 해결하지 않습니다.

이 실험은 PostgreSQL 19 primary와 standby를 새 Docker **internal network** 안에 만들고, 복제 상태를 관찰한 뒤 실험 primary만 강제 종료해 standby를 수동 승격합니다. network에 외부 연결·포트 게시가 없고 host volume/bind mount를 사용하지 않습니다. 이 단일 standby 실험은 production HA 설계나 무손실 동기 복제 보장이 아닙니다.

## 읽을 곳

- [PostgreSQL 19 §26.2 Log-Shipping Standby Servers](https://www.postgresql.org/docs/19/warm-standby.html): standby 동작과 streaming replication 설정
- [§26.3 Failover](https://www.postgresql.org/docs/19/warm-standby-failover.html): promote, 기존 primary와 재구성 주의
- [§26.2.3 Preparing the Primary for Standby Servers](https://www.postgresql.org/docs/19/warm-standby.html#STREAMING-REPLICATION): replication role, `pg_hba.conf`, `max_wal_senders`
- [`pg_basebackup`](https://www.postgresql.org/docs/19/app-pgbasebackup.html) · [`pg_ctl`](https://www.postgresql.org/docs/19/app-pg-ctl.html)
- [§27.2.5 WAL Sender Statistics](https://www.postgresql.org/docs/19/monitoring-stats.html#MONITORING-PG-STAT-REPLICATION-VIEW): `pg_stat_replication`

## 예측 먼저

개인 비공개 보관함에 `Q22 가설`을 만들고, 각 명령 묶음 전에 그 단계의 예측과 근거를 기록합니다.

| PostgreSQL | 내 예측과 근거 |
|---|---|
| 1. `pg_stat_replication`의 `state`, `sent_lsn`, `write_lsn`, `flush_lsn`, `replay_lsn`은 각각 어떤 진행 단계를 보여 줄까? | |
| 2. standby가 recovery 중일 때 같은 새 테이블·행을 조회하거나 수정하면 어떤 동작을 예상할까? | |
| 3. primary가 갑자기 사라진 뒤 수동 승격하면 어떤 절차가 자동으로 되지 않을까? | |
| 4. 비동기 복제에서 아직 standby가 재생하지 않은 acknowledged write에 대해 어떤 손실 가능성이 남을까? | |

## 실험 A — 외부 연결 없는 복제 환경 준비

아래 이름은 매 실행에서 유일해야 합니다. `docker network create`가 실패하면 기존 network를 재사용하거나 제거하지 말고 새 이름을 정합니다. 성공한 network ID와 각 성공한 `docker run`의 container ID를 기록합니다. 변수는 현재 shell에만 남으므로 cleanup이 끝날 때까지 IntelliJ의 같은 terminal session을 유지합니다.

```bash
RJ_PG_Q22_NET_NAME="rj-pg-q22-$(date +%s)"
RJ_PG_Q22_NET_ID=$(docker network create --internal "$RJ_PG_Q22_NET_NAME")
printf '%s\n' "$RJ_PG_Q22_NET_ID"
docker network inspect --format 'id={{.Id}} internal={{.Internal}}' "$RJ_PG_Q22_NET_ID"
```

internal 값이 활성화되어 있지 않거나 ID가 비면 중단합니다. PostgreSQL 공식 이미지가 선언한 Docker 관리형 익명 데이터 볼륨은 각 disposable container 내부의 실험 데이터에만 쓰이며 host 경로를 bind하지 않습니다. 아래 cleanup에서 이 새 container ID와 `-v`를 함께 사용해 해당 익명 volume만 지웁니다. 이 카드의 모든 `docker exec`는 새 ID에만 사용합니다.

```bash
RJ_PG_Q22_PRIMARY_NAME="rj-pg-q22-primary-$(date +%s)"
RJ_PG_Q22_PRIMARY_ID=$(docker run --network "$RJ_PG_Q22_NET_NAME" \
  --network-alias q22-primary --name "$RJ_PG_Q22_PRIMARY_NAME" -d \
  -e POSTGRES_HOST_AUTH_METHOD=trust postgres:19-alpine \
  -c wal_level=replica -c max_wal_senders=10 -c hot_standby=on)
printf '%s\n' "$RJ_PG_Q22_PRIMARY_ID"
```

이 `trust` 인증은 포트 게시가 없는 내부 실험망에서만 선택했습니다. 운영·공유·외부 연결 환경에서는 사용하지 않습니다. 이미지 초기화 중 임시 Unix-socket server를 오인하지 않도록 TCP loopback readiness를 최대 30초 확인합니다. 마지막 검사도 실패하면 다음 단계로 가지 말고 로그를 확인합니다.

```bash
for attempt in $(seq 1 30); do
  if docker exec "$RJ_PG_Q22_PRIMARY_ID" pg_isready -h 127.0.0.1 -U postgres -d postgres >/dev/null 2>&1; then break; fi
  sleep 1
done
docker exec "$RJ_PG_Q22_PRIMARY_ID" pg_isready -h 127.0.0.1 -U postgres -d postgres
docker logs --tail 20 "$RJ_PG_Q22_PRIMARY_ID"
```

replication 전용 role을 만들고, `pg_hba.conf`에 replication protocol 접속 규칙을 추가합니다. 줄 추가와 reload는 이 disposable primary에서만 합니다.

```bash
docker exec "$RJ_PG_Q22_PRIMARY_ID" psql -U postgres -d postgres \
  -c 'CREATE ROLE replicator WITH REPLICATION LOGIN;'
docker exec "$RJ_PG_Q22_PRIMARY_ID" sh -c \
  "printf '%s\\n' 'host replication replicator all trust' >> /var/lib/postgresql/19/docker/pg_hba.conf"
docker exec -u postgres "$RJ_PG_Q22_PRIMARY_ID" pg_ctl \
  -D /var/lib/postgresql/19/docker reload
```

standby 역할의 빈 container를 시작합니다. `sleep infinity`는 아직 DB server가 없는 standby 파일시스템을 준비하는 동안 container를 살려 둡니다.

```bash
RJ_PG_Q22_STANDBY_NAME="rj-pg-q22-standby-$(date +%s)"
RJ_PG_Q22_STANDBY_ID=$(docker run --network "$RJ_PG_Q22_NET_NAME" \
  --network-alias q22-standby --name "$RJ_PG_Q22_STANDBY_NAME" -d \
  --entrypoint sh postgres:19-alpine -c 'sleep infinity')
printf '%s\n' "$RJ_PG_Q22_STANDBY_ID"
```

ID가 확인된 뒤에만 replica container에서 base backup을 받아 standby 설정을 생성합니다.

```bash
docker exec -u postgres "$RJ_PG_Q22_STANDBY_ID" pg_basebackup \
  -h q22-primary -p 5432 -U replicator \
  -D /var/lib/postgresql/19/docker -R -X stream -P
docker exec -u postgres "$RJ_PG_Q22_STANDBY_ID" pg_ctl \
  -D /var/lib/postgresql/19/docker -l /tmp/q22-standby.log start
for attempt in $(seq 1 30); do
  if docker exec "$RJ_PG_Q22_STANDBY_ID" pg_isready -h 127.0.0.1 -U postgres -d postgres >/dev/null 2>&1; then break; fi
  sleep 1
done
docker exec "$RJ_PG_Q22_STANDBY_ID" pg_isready -h 127.0.0.1 -U postgres -d postgres
```

## 실험 B — WAL 전송·재생과 standby 읽기

새 표본을 primary에 만들기 전에 두 서버 상태를 각각 관찰합니다. 접속·재생 준비에 실패하면 다음 단계로 가지 말고 두 컨테이너의 로그와 network 연결을 확인합니다.

```bash
docker exec -it "$RJ_PG_Q22_PRIMARY_ID" psql -U postgres -d postgres
```

```sql
CREATE TABLE public.q22_events (
    event_id integer PRIMARY KEY,
    event_name text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT clock_timestamp()
);
INSERT INTO public.q22_events (event_id, event_name) VALUES (1, 'baseline');
SELECT state, sync_state, sent_lsn, write_lsn, flush_lsn, replay_lsn
FROM pg_stat_replication;
```

standby에서 `pg_is_in_recovery()`, `pg_last_wal_replay_lsn()`과 표본 테이블을 별도로 확인합니다. 복제 진행에는 시간이 걸릴 수 있으므로 동일한 관찰을 다시 하고, 재생 전·후 차이를 기록합니다.

```bash
docker exec -it "$RJ_PG_Q22_STANDBY_ID" psql -U postgres -d postgres
```

```sql
SELECT pg_is_in_recovery(), pg_last_wal_replay_lsn();
SELECT event_id, event_name, created_at FROM public.q22_events;
```

standby 상태에서 쓰기를 시도할지는 먼저 예측합니다. 오류가 나오면 오류 문장과 `pg_is_in_recovery()`를 함께 기록하고, 이 카드를 계속하기 위해 standby에 쓰기 권한을 억지로 부여하지 않습니다. `\q`로 두 psql session에서 나옵니다.

## 실험 C — 새 이벤트를 확인하고 수동 승격

primary에 두 번째 이벤트를 넣고, 복제 통계를 확인합니다.

```bash
docker exec "$RJ_PG_Q22_PRIMARY_ID" psql -U postgres -d postgres \
  -c "INSERT INTO public.q22_events (event_id, event_name) VALUES (2, 'before-failure');" \
  -c 'SELECT state, sent_lsn, write_lsn, flush_lsn, replay_lsn FROM pg_stat_replication;'
docker exec "$RJ_PG_Q22_STANDBY_ID" psql -U postgres -d postgres \
  -c 'SELECT pg_last_wal_replay_lsn();' \
  -c 'SELECT event_id, event_name FROM public.q22_events ORDER BY event_id;'
```

이제부터는 **이 카드에서 만든 primary ID만** 의도적으로 종료합니다. `docker kill`은 이 실험에서 primary 프로세스의 갑작스러운 소실을 모사합니다. 다른 container ID나 시스템에 사용하지 않습니다.

```bash
docker kill "$RJ_PG_Q22_PRIMARY_ID"
RJ_PG_Q22_FAILURE_DETECTED_AT=$(date +%s)
```

primary가 사라진 것과 standby가 여전히 recovery 중인 것은 별개입니다. 역할 상태를 예측한 뒤 standby를 직접 승격합니다.

```bash
docker exec -u postgres "$RJ_PG_Q22_STANDBY_ID" pg_ctl \
  -D /var/lib/postgresql/19/docker promote
docker exec "$RJ_PG_Q22_STANDBY_ID" psql -U postgres -d postgres \
  -c 'SELECT pg_is_in_recovery();' \
  -c 'SELECT event_id, event_name FROM public.q22_events ORDER BY event_id;'
```

읽기 확인 뒤 새 primary에 합성 행 하나를 쓰고 같은 행을 다시 읽어, 승격 후 write 경로도 확인합니다. 이 쓰기는 복제 전 장애의 RPO 표본이 아니라 새 primary가 쓰기 가능한지 확인하는 용도입니다.

```bash
docker exec "$RJ_PG_Q22_STANDBY_ID" psql -U postgres -d postgres \
  -c "INSERT INTO public.q22_events (event_id, event_name) VALUES (3, 'after-promotion');" \
  -c "SELECT event_id, event_name FROM public.q22_events WHERE event_id = 3;"
RJ_PG_Q22_RECOVERED_AT=$(date +%s)
printf 'measured recovery seconds=%s\n' "$((RJ_PG_Q22_RECOVERED_AT - RJ_PG_Q22_FAILURE_DETECTED_AT))"
```

기존 primary의 재접속이나 자동 승격은 이 절차에 포함되지 않습니다. 새 primary를 확인하고, event 목록·LSN·실패 감지부터 read/write 확인까지의 경과 시간을 기록합니다. 원래 primary를 되살려 같은 network에 그냥 연결하면 두 writable primary(split brain)가 될 수 있습니다. 복귀 절차에서는 반드시 fencing 후 재복제 또는 적절한 `pg_rewind` 절차를 설계해야 합니다.

## 복구 목표와 관찰 범위

- RTO 실험 시계는 primary 소실을 감지한 시점에 시작하고, 새 primary의 readiness와 위의 read/write 검사가 통과한 시점에 멈추도록 미리 정의합니다.
- 데이터 손실 분석에는 primary가 응답한 마지막 event, standby에서 확인된 마지막 event, 각 event의 client acknowledgment와 시간, `replay_lsn`을 함께 기록합니다. LSN 값 하나는 업무상 데이터 손실량을 바로 뜻하지 않습니다.
- 이번 구성은 asynchronous streaming replication입니다. 이 순서는 복제 상태와 이번 실행에서 복구된 event를 비교할 뿐, replay가 늦은 정확한 시점에 장애를 주입하지 않으므로 최악의 손실량이나 production RPO를 측정하지 않습니다. 단 한 번의 복제 관찰로 동기 복제·무손실·자동 failover를 주장하지 않습니다.
- 실험에는 fencing agent, connection pool 재구성, DNS/VIP 전환, backup restore, 재합류·failback, quorum manager, production load가 없습니다.

## 안전 종료

실제 기록한 ID가 이 카드에서 만든 세 값과 일치하는지 확인하고 해당 값만 제거합니다. 그 뒤 이 카드가 만든 network ID만 제거합니다. ID가 비거나 확인되지 않으면 cleanup을 실행하지 않습니다.

```bash
docker rm -fv "$RJ_PG_Q22_PRIMARY_ID" "$RJ_PG_Q22_STANDBY_ID"
docker network rm "$RJ_PG_Q22_NET_ID"
```

## 완료 조건

- [ ] 복제 연결·WAL 전송·standby replay를 각각 다른 관찰로 설명함
- [ ] recovery 중인 standby와 승격된 primary의 역할 차이를 확인함
- [ ] 실패 감지·fencing·승격·client 전환·재합류 중 이 카드가 수행하지 않은 일을 구분함
- [ ] 관찰한 마지막 event로 실험 RTO/RPO를 측정하고 비동기 손실 가능성을 기록함