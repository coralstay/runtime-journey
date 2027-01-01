---
type: quest
id: Q31
status: todo
runtimes: [jvm]
---
# Q31 Java/JVM 서비스의 요청 신뢰성과 스레드 진단

> [[00-START-HERE|시작 안내]] · [[Q17-jvm-concurrency-diagnostics|Q17 JVM 동시성 진단]] · [[Q27-timeout-retry-idempotency|Q27 Python timeout·retry·멱등성]] · [[Q28-observability-and-load|Q28 관측성과 부하]]

## 왜

Java 서비스의 요청 처리도 client timeout, 재시도, 중복 요청, 제한된 worker thread와 관측 가능성의 영향을 받습니다. client가 응답을 받지 못했다는 사실만으로 server가 작업을 실행하지 않았다고 결론 내릴 수는 없습니다. 이 실험은 Java 표준 JDK의 `HttpServer`, `ConcurrentHashMap`, `CountDownLatch`, 명시적 thread pool을 사용해 요청 상태와 JVM thread 상태를 연결합니다.

이것은 하나의 JVM 안에서 동작하는 loopback toy service입니다. 저장 상태는 heap에만 있고 process 종료 후 사라집니다. authentication, durable transaction, database 연동, framework의 connection pool, production SLO나 exactly-once 처리를 검증하지 않습니다. `jdk.httpserver`는 JDK 모듈의 간단한 HTTP server API이지 production server framework가 아닙니다.

## 준비와 원문

- IntelliJ에서 **비공개 작업 복사본**을 엽니다. `labs/practical/q31/` 디렉터리를 만들고 아래 `Q31Service.java`를 직접 입력합니다. 공개 기준 저장소의 `labs/`는 수정하지 않습니다.
- JDK 25와 `curl`, `jcmd`가 필요합니다. `jcmd`는 JDK 도구입니다. 포트 `8771`이 이미 사용 중이면 기존 process를 종료하지 말고, 코드와 아래 URL에서 사용할 포트를 함께 바꾸거나 다른 시점에 다시 시도합니다.
- compile/run은 IntelliJ 내장 터미널에서 저장소 루트 기준으로 입력합니다. 이 파일은 실험 코드이므로 일반 `make q` 테스트에 포함되지 않습니다.

Project 창에서 `labs` 안에 `practical`, 그 안에 `q31` 디렉터리를 차례로 만듭니다. 터미널을 쓴다면 저장소 루트에서 `mkdir -p labs/practical/q31`을 실행할 수 있습니다.

원문:

- [Java SE 25 `HttpServer`](https://docs.oracle.com/en/java/javase/25/docs/api/jdk.httpserver/com/sun/net/httpserver/HttpServer.html): JDK HTTP server API와 executor 설정
- [Java SE 25 `ConcurrentHashMap`](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/concurrent/ConcurrentHashMap.html): concurrent map의 연산 계약
- [Java SE 25 `CountDownLatch`](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/concurrent/CountDownLatch.html): gate와 happens-before 효과
- [`jcmd` JDK 25 도구](https://docs.oracle.com/en/java/javase/25/docs/specs/man/jcmd.html): 실행 중인 JVM 진단 명령
- [RFC 9110 §9.2.2 Idempotent Methods](https://www.rfc-editor.org/rfc/rfc9110.html#section-9.2.2): HTTP method의 idempotency와 자동 재시도 주의

## 예측 먼저

개인 보관함에 `Q31 가설`을 만들고, 한 번에 현재 질문만 예측합니다. 실행 전에는 상태 endpoint나 thread dump를 먼저 열지 않습니다.

| 질문 | 내 예측과 근거 |
|---|---|
| 1. 처음 보는 key의 요청에서 client가 응답을 기다리는 동안 server의 작업 상태는 어떻게 보일까? | |
| 2. client timeout 뒤 같은 key·같은 금액으로 재시도하면 어떤 응답과 상태가 관찰될까? | |
| 3. 첫 요청이 아직 응답 대기 중일 때 같은 key·다른 금액 또는 새 key를 보내면 무엇이 달라질까? | |
| 4. 첫 handler가 gate에서 대기할 때 JVM thread dump에서 어떤 상태·stack을 찾을 수 있을까? | |
| 5. thread pool 크기를 바꾸거나 process를 종료하면 관찰 범위와 보장은 어떻게 달라질까? | |

## 실험 A — Java/JVM loopback service

아래 코드를 `labs/practical/q31/Q31Service.java`에 직접 입력합니다.

```java
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public class Q31Service {
    private record Operation(long amount, String operationId) {}

    private static final ConcurrentHashMap<String, Operation> operations = new ConcurrentHashMap<>();
    private static final CountDownLatch responseGate = new CountDownLatch(1);
    private static final AtomicBoolean gateClaimed = new AtomicBoolean();

    public static void main(String[] args) throws IOException {
        AtomicInteger threadNumber = new AtomicInteger();
        ExecutorService workers = Executors.newFixedThreadPool(4, task ->
                new Thread(task, "q31-http-" + threadNumber.incrementAndGet()));
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 8771), 0);
        server.setExecutor(workers);
        server.createContext("/charge", Q31Service::charge);
        server.createContext("/state", Q31Service::state);
        server.createContext("/release", Q31Service::release);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.stop(0);
            workers.shutdownNow();
        }, "q31-shutdown"));
        server.start();
        System.out.println("Q31Service pid=" + ProcessHandle.current().pid()
                + " listening on http://127.0.0.1:8771");
    }

    private static void charge(HttpExchange exchange) throws IOException {
        try {
            if (!"POST".equals(exchange.getRequestMethod())) {
                respond(exchange, 405, "POST required\n");
                return;
            }
            String key = exchange.getRequestHeaders().getFirst("Idempotency-Key");
            if (key == null || !key.matches("[A-Za-z0-9._-]{1,64}")) {
                respond(exchange, 400, "valid Idempotency-Key required\n");
                return;
            }
            long amount;
            try {
                amount = Long.parseLong(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8).trim());
                if (amount < 0) {
                    throw new NumberFormatException("negative amount");
                }
            } catch (NumberFormatException error) {
                respond(exchange, 400, "body must be a non-negative integer\n");
                return;
            }

            Operation candidate = new Operation(amount, UUID.randomUUID().toString());
            Operation existing = operations.putIfAbsent(key, candidate);
            Operation operation = existing == null ? candidate : existing;
            if (existing != null && existing.amount() != amount) {
                respond(exchange, 409, "key already used with a different amount\n");
                return;
            }

            boolean firstRequest = existing == null;
            if (firstRequest && gateClaimed.compareAndSet(false, true)) {
                System.out.println("operation stored; first response is waiting at the gate");
                try {
                    responseGate.await(60, TimeUnit.SECONDS);
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                }
            }
            respond(exchange, firstRequest ? 201 : 200,
                    "operationId=" + operation.operationId() + " amount=" + operation.amount() + "\n");
        } finally {
            exchange.close();
        }
    }

    private static void state(HttpExchange exchange) throws IOException {
        try {
            StringBuilder body = new StringBuilder();
            operations.forEach((key, operation) -> body.append(key).append('\t')
                    .append(operation.amount()).append('\t').append(operation.operationId()).append('\n'));
            respond(exchange, 200, body.toString());
        } finally {
            exchange.close();
        }
    }

    private static void release(HttpExchange exchange) throws IOException {
        try {
            if (!"POST".equals(exchange.getRequestMethod())) {
                respond(exchange, 405, "POST required\n");
                return;
            }
            responseGate.countDown();
            respond(exchange, 204, "");
        } finally {
            exchange.close();
        }
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        exchange.sendResponseHeaders(status, status == 204 ? -1 : bytes.length);
        try {
            exchange.getResponseBody().write(bytes);
        } catch (IOException error) {
            System.out.println("response write failed; client may have disconnected");
        }
    }
}
```

서버를 compile하고 실행합니다.

```bash
cd labs/practical/q31
javac --add-modules jdk.httpserver Q31Service.java
java --add-modules jdk.httpserver Q31Service
```

서버가 시작되지 않거나 `Address already in use`가 나오면 실험을 멈춥니다. 기존 process를 종료하지 않습니다. 시작 로그에 표시된 이 실험의 PID를 따로 기록합니다.

## 실험 B — timeout, 재시도, 상태 관찰

각 질문에 대해 먼저 예측을 개인 기록에 적고, 아래 요청은 별도의 IntelliJ terminal에서 실행합니다. 첫 명령은 서버 응답을 기다리는 시간이 짧습니다. curl의 종료 상태와 server 상태 조회를 별개 증거로 기록합니다.

```bash
curl -i --max-time 1 -X POST http://127.0.0.1:8771/charge \
  -H 'Idempotency-Key: order-001' \
  --data '500'
printf 'curl exit=%s\n' "$?"
curl -i http://127.0.0.1:8771/state
```

첫 client 요청이 timeout된 직후, 첫 handler의 response gate를 아직 풀지 않은 상태에서 다음 요청을 **하나씩** 예측하고 실행합니다. 같은 key·같은 body, 같은 key·다른 body, 새 key·같은 body를 구분합니다. 각 요청 뒤 `/state`를 조회하고 status, body, 종료 상태, 기록된 operation을 비교합니다. 처음 요청의 서버 terminal에 `operation stored; first response is waiting at the gate`가 출력되지 않았다면 thread 대기 관찰로 해석하지 말고, 서버 시작·요청 경로 오류부터 확인합니다.

```bash
curl -i --max-time 3 -X POST http://127.0.0.1:8771/charge \
  -H 'Idempotency-Key: order-001' --data '500'
curl -i --max-time 3 -X POST http://127.0.0.1:8771/charge \
  -H 'Idempotency-Key: order-001' --data '700'
curl -i --max-time 3 -X POST http://127.0.0.1:8771/charge \
  -H 'Idempotency-Key: order-002' --data '500'
curl -i http://127.0.0.1:8771/state
```

마지막으로 첫 요청의 response gate를 풀고 server log와 `/state`를 다시 확인합니다.

```bash
curl -i -X POST http://127.0.0.1:8771/release
curl -i http://127.0.0.1:8771/state
```

이 예제는 `putIfAbsent`로 key별 상태를 먼저 기록한 다음 첫 response만 gate에서 기다립니다. 결과 불확정성과 중복 요청 처리를 관찰하기 위한 장치일 뿐, 재시도 정책·업무 transaction·durability의 정답 구현은 아닙니다. HTTP method의 idempotency와 application-level idempotency key 계약을 같은 개념으로 간주하지 마세요.

## 실험 C — JVM thread dump와 handler 대기

앞 실험의 서버를 `Ctrl+C`로 종료한 뒤 새로 시작해 gate가 초기화된 상태에서 실험합니다. 첫 `/charge` 요청을 다시 보내고 제한 시간으로 client가 끝난 직후, 서버 terminal에 gate 대기 로그가 보이면 **서버를 종료하거나 gate를 풀기 전에** 시작 로그의 PID를 사용합니다.

```bash
jcmd 12345 Thread.print
```

`12345`를 서버 시작 로그에 표시된 이 실험 JVM의 PID로 바꿉니다. `jcmd`와 서버는 같은 사용자 계정으로 실행해야 합니다. dump에서 `q31-http-...` 이름의 worker를 찾아 현재 상태와 stack을 기록합니다. `CountDownLatch.await`에 해당하는 frame이 있는지, 다른 worker가 `/state`나 `/release`를 처리할 수 있는지 확인합니다. `/state`는 `ConcurrentHashMap`을 순회하므로 여러 key가 동시에 바뀌는 경우 원자적 전체 snapshot이 아닙니다. dump는 한 순간의 표본입니다. 그 자체로 전체 JVM의 안전성·deadlock 부재·서비스 처리량을 증명하지 않습니다.

그 뒤 `/state`를 조회하고 `/release`를 호출해 gate를 해제한 다음 다시 dump를 수집해 차이를 비교합니다. 각 관찰 전에 개인 기록에 먼저 예측을 남깁니다. `newFixedThreadPool(4)`는 worker 수를 네 개로 고정하지만 작업 queue의 backpressure를 제공하지 않습니다. 여러 handler가 대기하면 worker가 요청 처리에서 막히고 나머지 요청은 queue에 쌓일 수 있음을 검토하되, 이 작은 실험에서 production 용량을 추정하지 않습니다.

## 종료와 완료 조건

서버를 실행한 terminal에서 `Ctrl+C`를 눌러 이 실험 process만 종료합니다. 재시도 실험을 마치기 전에 gate를 해제하고, IntelliJ가 다른 프로세스를 종료하지 않았는지 확인합니다. 입력한 Java 파일과 개인 기록은 공개 저장소에 추가하지 않습니다.

- [ ] client timeout과 server의 저장 상태를 별도 관찰함
- [ ] 같은 key 재시도, payload 충돌, 다른 key를 각각 구분함
- [ ] thread dump의 worker 상태와 server log·요청 시점을 연결함
- [ ] thread pool 제한의 효과와 JVM 내 관찰의 범위를 설명함
- [ ] in-memory 단일 JVM 실험이 durable idempotency, exactly-once, production readiness를 증명하지 않음을 기록함

## 다음 경로

Python `http.server`로 같은 timeout·멱등성 질문을 다루는 [[Q27-timeout-retry-idempotency|Q27]]과 비교합니다. 요청량·오류·latency를 재는 [[Q28-observability-and-load|Q28]]에서는 Java/JVM 서비스에 어떤 추가 metric·JFR·thread 관찰이 필요한지 다음 질문으로 설계해 보세요.