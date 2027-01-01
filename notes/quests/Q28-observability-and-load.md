---
type: quest
id: Q28
status: todo
runtimes: [cpython]
---
# Q28 사용자 지표·관측성과 제한된 부하

> [[00-START-HERE|시작 안내]] · [[Q16-jvm-memory-diagnostics|Q16 JVM 메모리 진단]] · [[Q19-postgresql-query-plans-and-operations|Q19 PostgreSQL 운영 진단]] · [[Q27-timeout-retry-idempotency|Q27 timeout과 재시도]] · [[Q31-java-jvm-service-reliability|Q31 Java/JVM 서비스 실험]]

## 왜

프로세스가 살아 있는 것과 사용자가 기능을 정상적으로 쓰는 것은 다릅니다. 관측성은 log·metric·trace 등 증거를 통해 시스템 상태와 요청 경로를 설명하는 방법입니다. 이 실험은 loopback HTTP 서비스에서 request rate·error·latency를 직접 모으고, 작고 제한된 동시 요청 수를 바꾸어 관찰합니다.

단일 로컬 프로세스의 짧은 부하는 용량 계획, production latency 목표, 분산 trace, JVM/DB 병목을 입증하지 않습니다. 네트워크·CPU·OS·클라이언트 조건도 결과에 영향을 줍니다. 이 카드는 다른 시스템으로 요청을 보내지 않습니다.

## 읽을 곳

- [Google SRE Book: Monitoring Distributed Systems](https://sre.google/sre-book/monitoring-distributed-systems/): latency·traffic·errors·saturation 관점
- [OpenTelemetry: Signals](https://opentelemetry.io/docs/concepts/signals/): traces, metrics, logs의 역할
- [OpenTelemetry semantic conventions: HTTP metrics](https://opentelemetry.io/docs/specs/semconv/http/http-metrics/): HTTP 관측 이름·정의
- [Python `http.server`](https://docs.python.org/3.14/library/http.server.html): 관찰용 toy server이며 production 서버가 아님

## 예측 먼저

개인 보관함에 `Q28 가설`을 만들고 매 실험 전에 현재 질문만 예측합니다.

| 운영 관측 질문 | 내 예측과 근거 |
|---|---|
| 1. readiness 응답이 정상인데 일부 사용자 요청이 실패하면 어떤 SLI가 문제를 보여 줄까? | |
| 2. 요청 수, 실패 수, 응답시간, 동시 처리량은 서로 무엇이 다를까? | |
| 3. 동시 요청 수를 올리면 p50과 p95 latency는 어떤 방향으로 변할 수 있을까? | |
| 4. 같은 부하에서 클라이언트 관측과 서버 로그가 다르면 무엇을 더 조사해야 할까? | |
| 5. 짧은 로컬 부하 결과를 production 용량으로 일반화할 수 없는 이유는 무엇일까? | |

## 실험 A — 계측 가능한 loopback 서비스

비공개 작업 복사본에 `labs/practical/q28_server.py`를 직접 만들고 다음 코드를 입력합니다. 먼저 Project 창에서 `labs/practical` 디렉터리를 만들거나 저장소 루트 터미널에서 다음을 실행합니다.

```bash
mkdir -p labs/practical
```

포트 `8767`이 비어 있는지 확인하고 `127.0.0.1`에만 바인딩합니다.

```python
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from collections import deque
import json
import threading
import time

lock = threading.Lock()
counts = {"requests": 0, "errors": 0}
latencies = deque(maxlen=1000)


class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        started = time.perf_counter()
        status = 200
        if self.path == "/work":
            time.sleep(0.05)
            body = b'{"result":"ok"}'
        elif self.path == "/fail":
            time.sleep(0.05)
            status = 503
            body = b'{"error":"synthetic failure"}'
        elif self.path == "/health":
            body = b'{"ready":true}'
        elif self.path == "/metrics":
            with lock:
                snapshot = {"counts": dict(counts), "latencies_seconds": list(latencies)}
            body = json.dumps(snapshot).encode()
        else:
            status = 404
            body = b'{"error":"not found"}'

        elapsed = time.perf_counter() - started
        if self.path != "/metrics":
            with lock:
                counts["requests"] += 1
                if status >= 500:
                    counts["errors"] += 1
                latencies.append(elapsed)

        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)


ThreadingHTTPServer(("127.0.0.1", 8767), Handler).serve_forever()
```

코드를 저장한 뒤 port listener를 확인합니다. 이미 사용 중이면 기존 프로세스를 종료하지 말고 코드의 port와 이후 URL을 같은 새 번호로 바꿉니다.

```bash
lsof -nP -iTCP:8767 -sTCP:LISTEN
```

IntelliJ terminal A에서 서버를 실행하고 켜 둡니다.

```bash
python3 labs/practical/q28_server.py
```

실험 전 별도 terminal B에서 `/health`, `/work`, `/fail`, `/metrics` 각각의 의미와 어느 경로가 사용자 SLI인지 예측합니다. 한 요청씩 보내고 HTTP 상태, 본문, client latency, 서버 metric의 counter·latency를 대조합니다.

```bash
curl -i http://127.0.0.1:8767/health
curl -i http://127.0.0.1:8767/work
curl -i http://127.0.0.1:8767/fail
curl -i http://127.0.0.1:8767/metrics
```

toy server의 `errors`는 HTTP status가 500 이상인 요청만 세며, 4xx·성공한 업무 결과의 의미를 정하지 않습니다. health는 readiness 흉내에 불과하며 dependency나 사용자 workflow를 검사하지 않습니다.

## 실험 B — 부하 수준을 제한해 비교

부하 client 코드를 비공개 작업 복사본의 `labs/practical/q28_load.py`에 직접 입력합니다. concurrency는 `1`, `4`, `8`만 사용하고 각 수준에서 40개씩, 총 120개 요청을 보냅니다. loopback 이외의 주소를 바꾸지 않습니다.

```python
from concurrent.futures import ThreadPoolExecutor
from urllib.error import HTTPError, URLError
from urllib.request import urlopen
import statistics
import time

URL = "http://127.0.0.1:8767/work"
REQUESTS = 40


def request_once(_):
    started = time.perf_counter()
    try:
        with urlopen(URL, timeout=3) as response:
            response.read()
            status = response.status
    except HTTPError as error:
        status = error.code
    except (TimeoutError, URLError):
        status = 0
    return status, time.perf_counter() - started


for concurrency in (1, 4, 8):
    with ThreadPoolExecutor(max_workers=concurrency) as pool:
        results = list(pool.map(request_once, range(REQUESTS)))
    durations = sorted(duration for _, duration in results)
    p50 = statistics.median(durations)
    p95 = durations[int((len(durations) - 1) * 0.95)]
    failures = sum(status != 200 for status, _ in results)
    print({"concurrency": concurrency, "requests": len(results), "failures": failures,
           "p50_seconds": p50, "p95_seconds": p95})
```

아래처럼 부하 client 앞뒤에서 `/metrics`를 조회합니다. 이 client는 세 concurrency 수준을 연속 실행하므로 server metric은 전체 120개 요청의 전후 누적 차이로 비교합니다. 각 수준별 latency·실패는 client 출력에서 따로 비교합니다.

```bash
curl -sS http://127.0.0.1:8767/metrics
python3 labs/practical/q28_load.py
curl -sS http://127.0.0.1:8767/metrics
```

코드의 p95는 정렬 표본에서 단순 index를 고르는 학습용 근사이며 percentile 정의·보간 방법은 도구마다 다를 수 있습니다. 이 코드는 작은 학습용 요청 generator입니다. 실제 load generator처럼 connection reuse, warm-up, open/closed workload 모델, coordinated omission 보정, 분산 client, 부하 단계 자동 중단을 다루지 않습니다.

## 실무 해석

- **SLI/SLO:** 어떤 사용자 작업, 성공 정의, latency percentile, 측정 창, 목표와 error budget을 정할지 카드가 대신 고르지 않습니다. 서비스 owner와 정합니다.
- **Metric cardinality:** 사용자 ID나 요청 고유 ID를 label에 넣지 않습니다. 고카디널리티는 저장 비용·조회 안정성을 해칠 수 있습니다.
- **Correlation:** latency 증가는 CPU·GC·lock·DB·network 중 하나의 원인이라고 단독 확정하지 않습니다. trace/log/metric과 시간 범위·대조 실험을 잇습니다.
- **Alert:** 사용자 영향이나 신뢰성 목표와 연결되지 않은 모든 로그·metric에 page를 걸지 않습니다. 탐지 지연과 오탐 비용도 검토합니다.

Java/JVM에서 요청 상태와 worker thread를 연결해 관찰하려면 [[Q31-java-jvm-service-reliability|Q31]]을 수행한 뒤, 이 카드의 사용자 중심 request·error·latency 관측과 비교합니다. Q31은 JVM thread dump를 포함하지만 metrics, tracing, production load 시험을 대체하지 않습니다.

## 종료와 완료 조건

서버 terminal에서 `Ctrl+C`로 이 실험 프로세스만 중지합니다.

- [ ] 사용자 기능 SLI와 process health를 구분함
- [ ] 요청량·오류·latency를 client/server 증거로 비교함
- [ ] concurrency 변화와 표본·환경 한계를 기록함
- [ ] 로컬 부하로 production capacity나 SLO 달성을 선언하지 않음