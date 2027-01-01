---
type: quest
id: Q27
status: todo
runtimes: [cpython]
---
# Q27 timeout·retry·멱등성

> [[00-START-HERE|시작 안내]] · [[Q25-deployment-and-rollback|Q25 배포와 롤백]] · [[Q24-incident-recovery-game-day|Q24 복합 장애 훈련]] · [[Q31-java-jvm-service-reliability|Q31 Java/JVM 비교 실험]]

## 왜

클라이언트가 timeout을 받았다는 사실은 서버가 요청을 처리하지 않았다는 뜻이 아닙니다. 서버가 작업을 반영한 뒤 응답이 늦거나 연결이 끊길 수 있습니다. 같은 작업을 무작정 재시도하면 중복 청구·중복 메시지 같은 업무 오류가 생길 수 있으므로 **요청 식별자, 멱등성 계약, 결과 조회·조정**을 설계해야 합니다.

이 카드는 실제 결제나 외부 서비스를 사용하지 않는 loopback Python toy server로 결과가 불확정인 쓰기 요청을 관찰합니다. 서버의 저장소는 프로세스 메모리이므로 재시작 시 사라집니다. 이는 production 수준의 durable idempotency 구현이 아닙니다.

## 읽을 곳

- [RFC 9110 §9.2.2: Idempotent Methods](https://www.rfc-editor.org/rfc/rfc9110.html#section-9.2.2): HTTP method 의미와 retry 관련 주의
- [AWS Builders' Library: Timeouts, retries, and backoff with jitter](https://aws.amazon.com/builders-library/timeouts-retries-and-backoff-with-jitter/): timeout·retry 정책
- [Stripe: Idempotent requests](https://docs.stripe.com/api/idempotent_requests): 특정 서비스 구현 사례이며 보편 표준은 아님
- [Python `http.server`](https://docs.python.org/3.14/library/http.server.html): 관찰용 로컬 서버이며 production 서버가 아님

## 예측 먼저

비공개 보관함에 `Q27 가설`을 만들고, 한 항목씩 예측한 뒤 다음 관찰을 수행합니다.

| HTTP / reliability 질문 | 내 예측과 근거 |
|---|---|
| 1. 서버가 쓰기를 반영한 직후 응답을 늦추면 짧은 client timeout 뒤 서버 상태는 어떨까? | |
| 2. 같은 idempotency key로 같은 payload를 재전송하면 어떤 계약이 필요할까? | |
| 3. 같은 key를 다른 payload와 함께 재사용하면 서버가 해야 할 일은 무엇일까? | |
| 4. 서로 다른 key로 재시도하면 중복 방지를 기대할 수 있을까? | |
| 5. 프로세스 재시작 뒤 in-memory key를 잃으면 어떤 문제가 남을까? | |

## 실험 A — 관찰 가능한 로컬 요청 처리기

IntelliJ에서 **비공개 작업 복사본의** `labs/practical/q27_server.py`를 직접 만들고 다음 코드를 입력합니다. 공개 기준 저장소의 파일이나 `labs/`는 변경하지 않습니다. 먼저 Project 창에서 `labs/practical` 디렉터리를 만들거나 저장소 루트 터미널에서 다음을 실행합니다.

```bash
mkdir -p labs/practical
```

포트 `8766`은 사용 가능한지 확인하고, 서버는 `127.0.0.1`에만 바인딩합니다.

```python
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import threading
import time
import uuid

operations = {}
operations_lock = threading.Lock()


class Handler(BaseHTTPRequestHandler):
    def send_json(self, status, value):
        body = json.dumps(value).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        try:
            self.wfile.write(body)
        except (BrokenPipeError, ConnectionResetError):
            pass

    def do_GET(self):
        if self.path != "/state":
            self.send_json(404, {"error": "not found"})
            return
        with operations_lock:
            snapshot = list(operations.values())
        self.send_json(200, {"operations": snapshot})

    def do_POST(self):
        if self.path != "/charge":
            self.send_json(404, {"error": "not found"})
            return
        key = self.headers.get("Idempotency-Key")
        if not key:
            self.send_json(400, {"error": "Idempotency-Key required"})
            return
        length = int(self.headers.get("Content-Length", "0"))
        if length <= 0 or length > 4096:
            self.send_json(400, {"error": "invalid body length"})
            return
        try:
            payload = json.loads(self.rfile.read(length))
            amount_cents = int(payload["amount_cents"])
            if amount_cents < 0:
                raise ValueError("amount must be non-negative")
        except (ValueError, KeyError, TypeError, json.JSONDecodeError):
            self.send_json(400, {"error": "invalid payload"})
            return

        with operations_lock:
            prior = operations.get(key)
            if prior and prior["amount_cents"] != amount_cents:
                conflict = True
                first_attempt = False
            else:
                conflict = False
                first_attempt = prior is None
                if first_attempt:
                    prior = {"operation_id": str(uuid.uuid4()), "amount_cents": amount_cents}
                    operations[key] = prior

        if conflict:
            self.send_json(409, {"error": "key reused with different request"})
            return
        if first_attempt:
            time.sleep(2.5)
        self.send_json(201 if first_attempt else 200, prior)


ThreadingHTTPServer(("127.0.0.1", 8766), Handler).serve_forever()
```

코드를 저장한 뒤 포트 listener를 확인합니다. 이미 사용 중이면 기존 프로세스를 종료하지 말고 코드의 port와 아래 URL을 같은 새 포트로 바꿉니다.

```bash
lsof -nP -iTCP:8766 -sTCP:LISTEN
```

IntelliJ terminal A에서 서버를 실행하고 실행 상태로 둡니다.

```bash
python3 labs/practical/q27_server.py
```

서버가 시작된 뒤 별도 IntelliJ terminal B에서 아래 요청을 실행합니다. `curl`의 종료 상태와 서버의 실제 상태를 따로 기록합니다. 첫 요청의 짧은 timeout은 의도한 실험 조건이지만, server가 시작하지 않은 경우 이를 timeout/retry 동작으로 해석하지 않습니다.

```bash
curl -i --max-time 1 -X POST http://127.0.0.1:8766/charge \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: order-001' \
  -d '{"amount_cents":500}'
printf 'curl exit=%s\n' "$?"
curl -i http://127.0.0.1:8766/state
```

첫 요청 timeout 직후 `/state`에서 서버 내부 상태를 관찰하고, 그 결과를 기록한 다음 같은 key와 같은 body를 재전송합니다. 재시도 뒤에도 `/state`를 조회합니다. 그 다음 같은 key에 다른 금액을 보내는 경우와 새 key를 쓰는 경우를 각각 별도로 예측·실행합니다.

```bash
curl -i --max-time 5 -X POST http://127.0.0.1:8766/charge \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: order-001' \
  -d '{"amount_cents":500}'
curl -i http://127.0.0.1:8766/state
```

그다음 두 요청을 따로 예측하고 실행합니다. 첫 요청은 같은 key에 다른 payload를 보내고, 두 번째 요청은 새 key로 같은 payload를 보냅니다.

```bash
curl -i --max-time 5 -X POST http://127.0.0.1:8766/charge \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: order-001' \
  -d '{"amount_cents":700}'
curl -i --max-time 5 -X POST http://127.0.0.1:8766/charge \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: order-002' \
  -d '{"amount_cents":500}'
curl -i http://127.0.0.1:8766/state
```

## 실험 B — retry 정책의 비용과 한계

각 요청의 key·payload·시각·client 종료 상태·서버 상태를 기록합니다. 같은 작업의 재시도는 논리적 operation을 식별하는 같은 key를 써야 한다는 설계와, 서로 다른 operation은 다른 key를 가져야 한다는 점을 원문과 관찰로 검토합니다.

- timeout 뒤 즉시 재시도할 때 첫 요청이 아직 처리 중이면 어떤 경합이 생길까요?
- exponential backoff와 jitter가 동시 재시도 폭주를 어떻게 줄이며, deadline·retry budget은 무엇을 제한할까요?
- idempotency record와 업무 데이터의 commit이 원자적이지 않으면 어떤 crash window가 남을까요?
- record의 TTL 만료, 같은 key의 다른 payload, client가 결과를 확인하지 못하는 경우를 각각 설계합니다.

이 toy server의 메모리 dictionary는 단일 프로세스 안에서만 유지됩니다. production에서는 key 범위·인증 주체·요청 fingerprint·중복 응답 저장·동시 요청 동기화·durable transaction·TTL·장애 복구와 downstream 효과를 함께 설계해야 합니다. 외부 결제/메일/메시지를 연결하지 않습니다.

Java/JVM에서도 같은 질문을 JDK HTTP server와 worker thread 관점에서 실험하려면 [[Q31-java-jvm-service-reliability|Q31]]으로 이어갑니다. 두 실험의 in-memory 상태·동시성 제어 방식이 같다는 뜻은 아니므로, client 관찰과 server 내부 증거를 각각 비교합니다.

## 종료와 완료 조건

서버를 실행한 IntelliJ terminal에서 `Ctrl+C`로 이 프로세스만 중지합니다. 실험 코드와 개인 관찰 결과는 비공개 작업 복사본·개인 보관함에 남기며 공개 저장소에 push하지 않습니다.

- [ ] timeout과 서버 측 작업 결과가 다를 수 있음을 관찰·설명함
- [ ] 동일 key/동일 payload, 동일 key/다른 payload, 새 key를 구분함
- [ ] 재시도 제한·backoff·jitter·deadline의 역할을 설명함
- [ ] in-memory demo가 durable idempotency나 exactly-once 처리를 증명하지 않음을 기록함