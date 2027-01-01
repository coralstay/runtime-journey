---
type: quest
id: Q25
status: todo
runtimes: [cpython]
---
# Q25 배포·상태 확인·롤백

> [[00-START-HERE|시작 안내]] · [[Q13-packaging-and-deployment|Q13 패키징과 배포]] · [[Q24-incident-recovery-game-day|Q24 복합 장애 훈련]]

## 왜

배포는 파일을 복사하는 한 번의 명령이 아닙니다. 변경된 artifact를 식별하고, 기존 버전과 공존할 수 있는지 확인하고, 사용자 관점의 상태를 검증하며, 문제가 생기면 어떤 버전으로 어떻게 되돌릴지 준비해야 합니다. 이 실험은 같은 loopback HTTP endpoint가 가리키는 작은 릴리스 디렉터리를 바꾸어 **릴리스 전환과 롤백의 개념**을 관찰합니다.

이 실험은 실제 배포 플랫폼, 다중 인스턴스, 트래픽 분할, 데이터베이스 변경, 인증·TLS, production readiness를 재현하지 않습니다. 앱 프로세스를 바꾸지 않는 파일 전환만 시험합니다. 실제 배포는 조직의 승인된 절차와 배포 시스템에서만 훈련합니다.

## 읽을 곳

- [Google SRE Book: Release Engineering](https://sre.google/sre-book/release-engineering/): 반복 가능하고 검증 가능한 release
- [The Twelve-Factor App: Processes](https://12factor.net/processes): 실행 중인 프로세스와 배포 단위에 대한 관점
- [Python `http.server`](https://docs.python.org/3.14/library/http.server.html): 이 카드의 로컬 관찰용 서버이며 production 서버가 아님
- [[Q13-packaging-and-deployment|Q13]]: artifact가 무엇을 포함하는지와 실제 배포의 차이

## 예측 먼저

저장소 밖의 개인 비공개 보관함에 `Q25 가설`을 만들고, 한 질문씩 예측한 다음 해당 실험을 합니다.

| 운영 질문 | 내 예측과 근거 |
|---|---|
| 1. 릴리스 디렉터리를 교체했을 때 이미 실행 중인 HTTP 서버는 어떤 상태를 제공할까? | |
| 2. `health` 파일 조회와 사용자 작업 성공 검사는 무엇이 다를까? | |
| 3. 새 버전 전환 뒤 이전 릴리스가 남아 있으면 어떤 롤백 선택지가 생길까? | |
| 4. 파일/프로세스 롤백만으로 DB 변경까지 안전하게 되돌릴 수 있을까? | |
| 5. 성공한 로컬 한 번의 전환이 보장하지 않는 것은 무엇일까? | |

## 실험 A — 두 릴리스와 loopback 서비스

아래는 개인 실험용 임시 디렉터리만 만듭니다. 공개 작업본이나 `labs/`에는 파일을 만들지 마세요. `mktemp`가 실패하면 임의 경로를 지우지 말고 멈춥니다.

```bash
RJ_Q25_ROOT=$(mktemp -d "${TMPDIR:-/tmp}/runtime-journey-q25.XXXXXX") || { printf 'mktemp failed; stop here\n' >&2; exit 1; }
printf 'experiment root: %s\n' "$RJ_Q25_ROOT"
mkdir -p "$RJ_Q25_ROOT/releases/v1" "$RJ_Q25_ROOT/releases/v2"
printf 'release=v1\n' > "$RJ_Q25_ROOT/releases/v1/index.html"
printf 'health=ready\n' > "$RJ_Q25_ROOT/releases/v1/health.txt"
printf 'release=v2\n' > "$RJ_Q25_ROOT/releases/v2/index.html"
printf 'health=ready\n' > "$RJ_Q25_ROOT/releases/v2/health.txt"
ln -s releases/v1 "$RJ_Q25_ROOT/current"
```

사용하지 않는 loopback 포트 하나를 정합니다. 예제는 `8765`이며 이미 사용 중이면 다른 포트를 고릅니다. 먼저 listener를 확인합니다. 출력이 있으면 그 포트는 사용하지 말고 listener 확인 port, `RJ_Q25_PORT`, URL의 port를 모두 같은 새 번호로 바꿉니다.

```bash
lsof -nP -iTCP:8765 -sTCP:LISTEN
```

포트가 비어 있으면 서버를 loopback 주소에만 바인딩하고, 같은 IntelliJ terminal session에서 PID를 보관합니다.

```bash
RJ_Q25_PORT=8765
python3 -m http.server --bind 127.0.0.1 --directory "$RJ_Q25_ROOT/current" "$RJ_Q25_PORT" > "$RJ_Q25_ROOT/server.log" 2>&1 &
RJ_Q25_PID=$!
printf 'server pid=%s port=%s\n' "$RJ_Q25_PID" "$RJ_Q25_PORT"
for attempt in $(seq 1 10); do
  if curl --fail --silent "http://127.0.0.1:$RJ_Q25_PORT/index.html" >/dev/null; then break; fi
  sleep 1
done
curl --fail --show-error "http://127.0.0.1:$RJ_Q25_PORT/index.html"
curl --fail --show-error "http://127.0.0.1:$RJ_Q25_PORT/health.txt"
```

조회 결과에서 현재 릴리스의 식별 정보와 관찰한 실제 상태를 기록합니다. 서버가 뜨지 않거나 포트가 이미 사용 중이면 기존 프로세스에 신호를 보내지 말고 포트를 바꾸어 다시 시작합니다.

## 실험 B — 릴리스 전환과 롤백

새 릴리스가 준비됐다는 뜻과 서비스가 그 릴리스를 제공한다는 뜻을 구분합니다. 먼저 새 symlink를 별도 이름으로 준비하고, 같은 파일시스템 안에서 `os.replace`로 `current`를 교체합니다.

```bash
cd "$RJ_Q25_ROOT"
ln -s releases/v2 current.next
python3 -c 'import os; os.replace("current.next", "current")'
curl --fail --show-error "http://127.0.0.1:$RJ_Q25_PORT/index.html"
curl --fail --show-error "http://127.0.0.1:$RJ_Q25_PORT/health.txt"
```

새 릴리스가 예상한 기능·상태 검사를 통과했다고 판단할 근거를 기록합니다. health 응답 하나만으로 실제 사용자 기능·데이터·의존 서비스가 정상이라고 판정하지 않습니다. 검사가 실패했다면 전환 시각·요청 결과·로그를 개인 기록에 남깁니다.

같은 방식으로 `current`를 `releases/v1`로 원자적으로 바꿔 이전 릴리스 복귀를 관찰합니다. 성공한 파일 교체, 서비스가 이전 파일을 읽은 사실, 사용자 요청이 정상화된 사실은 각각 다른 확인 항목입니다. 롤백을 수행하기 전에 이전 릴리스가 여전히 존재하고 실행에 필요한 설정과 호환되는지 확인합니다.

```bash
ln -s releases/v1 rollback.next
python3 -c 'import os; os.replace("rollback.next", "current")'
curl --fail --show-error "http://127.0.0.1:$RJ_Q25_PORT/index.html"
curl --fail --show-error "http://127.0.0.1:$RJ_Q25_PORT/health.txt"
```

## 질문별 기록과 비틀어 보기

- 릴리스 디렉터리에서 사용 중인 파일을 직접 덮어쓰는 방식과 새 릴리스 준비 후 포인터를 바꾸는 방식은 실패 시 어떤 차이가 날까요?
- 새 버전이 DB 스키마를 변경했다면 애플리케이션 파일만 과거 버전으로 돌리는 것이 왜 충분하지 않을 수 있을까요? [[Q26-database-migration|Q26]]의 확장/축소 절차와 비교합니다.
- 더 비틀어 보기: `health.txt`를 제거하거나 v2의 페이지에 오류를 기록하고, 어떤 검사가 전환을 막아야 하는지 먼저 설계합니다. 다른 프로세스나 실제 서비스에 장애를 만들지 않습니다.

## 안전 종료

먼저 PID가 이 카드에서 방금 시작한 서버인지 확인합니다. `ps` 출력에서 실행 명령이 이 카드의 `python3 -m http.server`이고 PID가 `RJ_Q25_PID`와 같을 때만 다음 `kill`을 실행합니다. 서버가 이미 종료됐거나 다른 명령이면 신호를 보내지 않습니다. 종료 명령은 이 실험에서 얻은 `RJ_Q25_PID`만 대상으로 합니다.

```bash
ps -p "$RJ_Q25_PID" -o pid=,command=
case "$(ps -p "$RJ_Q25_PID" -o command= 2>/dev/null)" in
  *"python3 -m http.server"*) kill "$RJ_Q25_PID"; wait "$RJ_Q25_PID" 2>/dev/null || true ;;
  *) printf 'server PID does not match this experiment; do not signal it\n' ;;
esac
```

임시 디렉터리를 정리하려면 실제 경로가 `mktemp`에서 받은 값인지 확인하고 그 경로만 제거합니다. 변수가 비어 있거나 출력 경로가 예상한 임시 경로가 아니면 삭제하지 않습니다.

```bash
case "$RJ_Q25_ROOT" in
  "${TMPDIR:-/tmp}"/runtime-journey-q25.*) rm -rf "$RJ_Q25_ROOT" ;;
  *) printf 'unexpected experiment path; leave it untouched: %s\n' "$RJ_Q25_ROOT" ;;
esac
```

## 완료 조건

- [ ] 릴리스 artifact 준비, 활성화, 사용자 관점 검증, 롤백을 구분함
- [ ] health 확인과 실제 서비스 기능 확인의 차이를 설명함
- [ ] 애플리케이션 롤백과 데이터베이스 스키마 롤백이 별개임을 설명함
- [ ] 로컬 실험이 다중 인스턴스·트래픽 전환·production 배포를 검증하지 않았음을 기록함