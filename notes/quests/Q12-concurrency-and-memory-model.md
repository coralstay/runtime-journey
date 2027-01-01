---
type: quest
id: Q12
status: planned
runtimes: [jvm, cpython, llvm]
---
# Q12 동시성과 메모리 모델

> [[00-START-HERE|Home]] · 전체 카드는 계획 단계입니다. 아래 첫 실험은 Java `Thread.join()`을 통한 한 가지 관찰 관계만 다룹니다.

## 질문
스레드가 같은 변수를 볼 때 무엇이 보장되나? JMM의 happens-before, free-threaded CPython, LLVM atomic ordering.

## 첫 따라 하기 — 시작과 join

### 실행 전에 생각하기
공유 변수에 쓰는 스레드를 시작한 뒤 `join()`이 돌아온 다음 읽으면 어떤 결과를 허용해야 하는지, `join()`을 제거하면 어떤 보장이 사라지는지 예측합니다. “이번 실행에서 본 값”과 “JMM이 보장하는 값”을 별도로 적습니다.

### 직접 입력하고 관찰하기
먼저 `mkdir -p labs/jvm/scratch/q12`를 실행한 뒤 `JoinProbe.java`를 직접 작성합니다.

```java
package journey.q12;

public class JoinProbe {
  static int shared;

  public static void main(String[] args) throws InterruptedException {
    Thread writer = new Thread(() -> shared = 42);
    writer.start();
    writer.join();
    System.out.println(shared);
  }
}
```

컴파일·실행한 뒤, 출력이 어떤 동기화 관계의 뒤에서 읽혔는지 [JLS §17.4.5](https://docs.oracle.com/javase/specs/jls/se25/html/jls-17.html#jls-17.4.5)로 설명합니다.

```bash
mkdir -p labs/jvm/scratch/q12/classes
javac -d labs/jvm/scratch/q12/classes labs/jvm/scratch/q12/JoinProbe.java
java -cp labs/jvm/scratch/q12/classes journey.q12.JoinProbe
```

### 기록하고 비틀기
- 출력과 근거 문장을 기록한 뒤 `join()`을 제거하고 예측을 다시 씁니다. 한 번 또는 여러 번 실행한 결과로 안전성을 증명하지 않습니다.
- 경쟁 상태를 만들어 결과를 기대하지 말고, 다음에는 동기화·원자 변수의 명세상 보장과 구현 관찰을 따로 설계합니다.
- CPython의 GIL/free-threaded build와 C atomic ordering은 별도의 비교이며, 이 Java 실험의 결과를 다른 경로에 일반화하지 않습니다.
- JMM의 volatile publication·복합 연산과 `jcmd Thread.print` 관찰은 [[Q17-jvm-concurrency-diagnostics|Q17 JVM 동시성 진단]]에서, C++ data race와 TSan은 [[Q18-cpp-memory-and-sanitizers|Q18 C++ 메모리와 sanitizer]]에서 이어서 봅니다.

## 후속 질문 후보 (계획)
- Java에서 쓰기 스레드와 읽기 스레드 사이에 어떤 동기화 관계가 있어야 할까? [JLS §17.4.5](https://docs.oracle.com/javase/specs/jls/se25/html/jls-17.html#jls-17.4.5)의 happens-before를 먼저 확인한다.
- CPython에서 GIL 유무에 따라 같은 공유 상태 실험의 전제는 어떻게 달라질까? [free-threading 안내](https://docs.python.org/3.14/howto/free-threading-python.html)에서 실행 빌드와 제한을 확인한다.
- LLVM atomic ordering을 바꾸면 어떤 순서 제약을 예상할까? [LLVM Memory Model](https://llvm.org/docs/LangRef.html#memory-model-for-concurrent-operations)을 읽고 반복 실행의 우연한 결과를 보장으로 오인하지 않는다.

## 심화 읽을 곳과 도구 (계획)
JLS 17장 · PEP 703 · LangRef "Memory Model for Concurrent Operations" · `jcmd Thread.print`
