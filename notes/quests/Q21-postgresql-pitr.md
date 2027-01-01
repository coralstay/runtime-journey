---
type: quest
id: Q21
status: todo
runtimes: [postgresql]
---
# Q21 PostgreSQL WAL 아카이빙과 시점 복구(PITR)

> [[00-START-HERE|시작 안내]] · [[Q19-postgresql-query-plans-and-operations|Q19 질의 계획과 운영]] · [[postgresql-map|PostgreSQL 학습 지도]]

## 왜

논리 백업(`pg_dump`)은 선택한 데이터베이스 객체의 복원 실험이고, PITR(point-in-time recovery)은 **물리 base backup에 그 시점까지의 WAL(write-ahead log) archive를 재생**해 클러스터를 복구하는 절차입니다. 백업이 성공했다는 사실만으로 목표 시점·복구 시간·다른 호스트에서의 내구성이 검증되지는 않습니다.

이 카드는 PostgreSQL 19 컨테이너 한 개 안에 base backup과 WAL archive를 두고, 격리된 클러스터를 특정 시점으로 복구하는 학습 실험입니다. 모든 데이터가 같은 컨테이너의 임시 파일시스템에 있으므로 **컨테이너나 호스트 손실에 대비한 백업이 아닙니다.** 운영 DB, 기존 컨테이너, host volume, 외부 네트워크는 사용하지 않습니다.

## 읽을 곳

- [PostgreSQL 19 §25.3 Continuous Archiving and Point-in-Time Recovery](https://www.postgresql.org/docs/19/continuous-archiving.html): base backup, WAL archive, recovery target
- [§25.3.2 Making a Base Backup](https://www.postgresql.org/docs/19/continuous-archiving.html#BACKUP-BASE-BACKUP) · [`pg_basebackup`](https://www.postgresql.org/docs/19/app-pgbasebackup.html)
- [§19.5 Write Ahead Log](https://www.postgresql.org/docs/19/runtime-config-wal.html): `wal_level`, `archive_mode`, `archive_command`
- [§26.2 Log-Shipping Standby Servers](https://www.postgresql.org/docs/19/warm-standby.html): archive recovery와 standby 동작

## 준비와 안전 규칙

- Docker 호환 컨테이너 런타임과 PostgreSQL 19 이미지가 필요합니다. Q19와 달리 복구 설정을 위해 서버 프로세스를 멈춘 동안에도 컨테이너 shell을 유지합니다.
- 아래 실험은 `--network none`, 포트 게시 없음, host volume/bind mount 없음으로 새 컨테이너 안에서만 합니다. 공식 PostgreSQL 이미지가 `PGDATA`에 Docker 관리형 익명 volume을 만들 수 있으므로 그 volume도 이 disposable container에만 속합니다. 실행 명령이 실패하거나 ID가 비면 즉시 멈춥니다. 기존 이름과 충돌하면 기존 컨테이너를 재사용·삭제하지 말고 새 이름을 정합니다.
- 복구 시 원래 `data` 디렉터리를 같은 컨테이너 안에서 이름 변경합니다. 이 절차는 실험 데이터만 사용해야 합니다. 명령에 오류가 있거나 원래 데이터가 예상한 임시 실험본이 아니면 진행하지 않습니다.
- `docker exec`와 cleanup에는 이 카드에서 방금 반환된 컨테이너 ID만 사용합니다. 종료 때까지 같은 터미널 session을 유지합니다.

## 예측 먼저

개인 비공개 보관함에 `Q21 가설`을 만들고, 각 단계 직전에 현재 질문의 예측과 근거를 기록합니다.

| PostgreSQL | 내 예측과 근거 |
|---|---|
| 1. `archive_mode=on`과 성공한 `archive_command`가 각각 어떤 역할을 할까? | |
| 2. base backup 이후 WAL archive가 없으면 그 backup만으로 어떤 시점까지 복구할 수 있을까? | |
| 3. 복구 목표 시각 전에 커밋된 행과 뒤에 커밋된 행은 복구 후 어떤 상태일까? | |
| 4. 같은 컨테이너의 임시 archive로 확인한 것이 host 장애·site 장애에 대해 무엇을 입증하지 못할까? | |

## 실험 A — archive 설정이 있는 격리 서버 시작

저장소 루트의 IntelliJ 터미널에서 실행합니다. 이름은 초 단위 시간으로 새로 만들며, 이미 존재한다면 이름 끝에 다른 suffix를 붙입니다.

```bash
RJ_PG_Q21_NAME="rj-pg-q21-$(date +%s)"
RJ_PG_Q21_ID=$(docker run --network none --name "$RJ_PG_Q21_NAME" -d \
  -e POSTGRES_HOST_AUTH_METHOD=trust --entrypoint sh postgres:19-alpine -c \
  'docker-entrypoint.sh postgres -c wal_level=replica -c archive_mode=on -c "archive_command=test ! -f /tmp/%f && cp %p /tmp/%f" -c archive_timeout=1s & wait $!; sleep infinity')
```

`POSTGRES_HOST_AUTH_METHOD=trust`는 초기화를 위해서만 지정하며 `--network none`인 이 disposable 실험에서만 허용합니다. 외부·공유 환경이나 운영 DB에 사용하지 않습니다.

ID가 비어 있지 않은지 확인하고 `docker inspect`에서 네트워크가 `none`, host bind mount가 없는지 확인합니다. 이미지가 만든 익명 volume은 이 컨테이너의 임시 `PGDATA`입니다. initdb 중 임시 Unix-socket server를 readiness로 오인하지 않도록 TCP loopback을 제한된 시간 동안 검사합니다.

```bash
printf '%s\n' "$RJ_PG_Q21_ID"
docker inspect --format 'id={{.Id}} network={{.HostConfig.NetworkMode}} mounts={{json .Mounts}}' "$RJ_PG_Q21_ID"
for attempt in $(seq 1 30); do
  if docker exec "$RJ_PG_Q21_ID" pg_isready -h 127.0.0.1 -U postgres -d postgres >/dev/null 2>&1; then break; fi
  sleep 1
done
docker exec "$RJ_PG_Q21_ID" pg_isready -h 127.0.0.1 -U postgres -d postgres
```

`pg_isready`가 준비되지 않았다고 하면 다음 단계로 가지 말고 `docker logs "$RJ_PG_Q21_ID"`로 시작 오류를 조사합니다. 이 실험에서만 사용할 테이블을 만들고, 기준 행을 넣은 뒤 WAL segment 전환을 요청합니다.

```bash
docker exec -it "$RJ_PG_Q21_ID" psql -U postgres -d postgres
```

```sql
SET TIME ZONE 'UTC';
CREATE SCHEMA q21;
CREATE TABLE q21.recovery_probe (
    event text PRIMARY KEY,
    created_at timestamptz NOT NULL DEFAULT clock_timestamp()
);
INSERT INTO q21.recovery_probe (event) VALUES ('before-target');
SELECT pg_switch_wal();
SELECT archived_count, failed_count, last_archived_wal, last_archived_time
FROM pg_stat_archiver;
```

`pg_stat_archiver`를 반복 관찰해 archive 성공·실패를 기록합니다. 실패가 계속되면 backup으로 넘어가지 말고 로그와 `archive_command`를 조사합니다. `psql`에서 `\q`로 나옵니다.

## 실험 B — base backup과 복구 목표 생성

실험용 물리 backup을 컨테이너 내부 `/tmp`에 만듭니다. 명령이 끝난 뒤에도 primary 서버는 계속 실행됩니다.

```bash
docker exec -u postgres "$RJ_PG_Q21_ID" pg_basebackup \
  -U postgres -D /tmp/q21-base -Fp -Xs -P
```

다시 `psql`을 열고 UTC 기준 recovery target 시각을 출력해 **개인 기록에 그대로 옮깁니다**. 이 시각은 아직 다음 행을 넣기 전입니다. 카드에 실제 시각을 미리 적지 않습니다.

```bash
docker exec -it "$RJ_PG_Q21_ID" psql -U postgres -d postgres
```

```sql
SET TIME ZONE 'UTC';
SELECT clock_timestamp() AS recovery_target_time;
SELECT pg_sleep(2);
INSERT INTO q21.recovery_probe (event) VALUES ('after-target');
SELECT pg_switch_wal();
SELECT archived_count, failed_count, last_archived_wal, last_archived_time
FROM pg_stat_archiver;
```

목표 시각과 뒤 행의 커밋 순서를 기록합니다. `pg_switch_wal()` 뒤 archiver가 파일을 보관했는지 확인하고 `\q`로 종료합니다. backup이 시작된 뒤의 WAL이 archive되지 않았거나 시각을 기록하지 않았다면 복구 시도 전에 원인을 바로잡습니다.

## 실험 C — 새 data 디렉터리에서 목표 시점으로 복구

먼저 PostgreSQL child server를 정상 종료합니다. 컨테이너 안의 shell은 남아 있어 backup·archive와 복구 파일을 다룰 수 있습니다.

```bash
docker exec -u postgres "$RJ_PG_Q21_ID" pg_ctl \
  -D /var/lib/postgresql/19/docker -m fast -w stop
```

원래 클러스터 디렉터리를 보존 이름으로 옮기고 base backup을 복사합니다. 이때 다른 경로를 입력하지 않습니다.

```bash
docker exec "$RJ_PG_Q21_ID" sh -c \
  'mv /var/lib/postgresql/19/docker /var/lib/postgresql/primary-data && cp -a /tmp/q21-base /var/lib/postgresql/19/docker && chown -R postgres:postgres /var/lib/postgresql/19/docker'
```

아래 `PASTE_THE_UTC_TIME_YOU_RECORDED`를 실험 B에서 **직접 기록한 실제 시각**으로 바꿉니다. `postgresql.auto.conf`는 복원 실험본에서만 작성하고, `recovery.signal`이 archive recovery를 시작하게 합니다.

```bash
docker exec -i "$RJ_PG_Q21_ID" sh -c \
  'cat > /var/lib/postgresql/19/docker/postgresql.auto.conf' <<'EOF'
restore_command = 'cp /tmp/%f %p'
recovery_target_time = 'PASTE_THE_UTC_TIME_YOU_RECORDED'
recovery_target_action = 'promote'
EOF
docker exec "$RJ_PG_Q21_ID" sh -c \
  'touch /var/lib/postgresql/19/docker/recovery.signal && chown -R postgres:postgres /var/lib/postgresql/19/docker'
docker exec -u postgres "$RJ_PG_Q21_ID" pg_ctl \
  -D /var/lib/postgresql/19/docker -l /tmp/q21-recovery.log start
```

서버가 시작되지 않으면 결과를 추측하지 말고 `docker exec "$RJ_PG_Q21_ID" cat /tmp/q21-recovery.log`와 `docker logs`를 확인합니다. 준비된 뒤 복구 상태와 두 표본 행을 조회합니다.

```bash
docker exec "$RJ_PG_Q21_ID" pg_isready -h 127.0.0.1 -U postgres -d postgres
docker exec -it "$RJ_PG_Q21_ID" psql -U postgres -d postgres
```

```sql
SELECT pg_is_in_recovery();
SELECT event, created_at FROM q21.recovery_probe ORDER BY created_at;
SELECT pg_current_wal_lsn();
```

기록한 목표 시각과 관찰한 행 집합을 비교하고, archive log에서 recovery가 어디까지 진행됐는지 확인합니다. 읽은 DB의 sample row, `pg_is_in_recovery()`와 log를 각각 증거로 기록합니다. base backup 생성, archive 전송, recovery target, `recovery.signal`, timeline을 한 원인으로 뭉뚱그리지 않습니다.

복구 중 `restore_command`가 존재하지 않는 archive 파일을 요청하면 `cp`의 “file not found” 진단이 로그에 남을 수 있습니다. 그 한 줄만으로 복구 실패나 성공을 결론 내리지 말고, recovery가 목표에 도달했는지, 서버가 정상 준비됐는지, `pg_is_in_recovery()`와 sample row가 일치하는지 함께 확인합니다. recovery가 진행되지 않거나 target 뒤 행까지 나타나면 실행 로그와 target 시각·archive 상태를 다시 조사합니다.

## RTO/RPO를 측정하는 실험 노트

- RTO 목표는 “명령이 성공한 시간”이 아니라 사전에 정의한 **서비스 복구 판정**까지 걸리는 허용 시간입니다. 이 카드에서는 DB가 ready이고 복구 후 검사 쿼리가 성공한 시점을 실험 종료 기준으로 삼을 수 있습니다.
- RPO 목표는 장애 전에 허용할 수 있는 데이터 손실 범위입니다. 실험에서는 UTC target, 마지막으로 확인한 commit, 복구된 마지막 업무 이벤트를 기록합니다. 시스템 clock·commit 시각만으로 업무 데이터의 안전성을 일반화하지 않습니다.
- 실제 복구 시각, 마지막 복구 이벤트, 누락/보존된 표본, 명령·오류·대기 시간을 남깁니다. 목표치와 한 번 측정한 실험치를 구분합니다.

## 안전 종료

기록한 컨테이너 ID를 대조하고, 이 카드에서 만든 ID만 제거합니다. ID가 비거나 다르면 명령을 실행하지 않습니다.

```bash
docker rm -fv "$RJ_PG_Q21_ID"
```

## 완료 조건과 범위

- [ ] base backup, WAL archive, recovery target의 역할을 서로 구분함
- [ ] 목표 시각을 직접 기록하고 복구 후 실제 행·상태·로그를 대조함
- [ ] 목표 RTO/RPO와 이 실험의 측정값·검증 한계를 따로 적음
- [ ] archive 저장 위치를 primary와 같은 컨테이너에 둔 한계를 설명함

이 실험은 RDBMS 데이터 파일과 WAL의 복구 흐름을 이해하는 용도입니다. 독립 백업 저장소, 암호화·접근 통제, archive monitoring, PITR 자동화, backup retention, 실제 storage 장애와 조직의 복구 승인 절차는 별도 학습·훈련 대상입니다.