---
type: quest
id: Q17
status: todo
runtimes: [jvm]
---
# Q17 JVM 동시성 진단: 가시성, 원자성, thread dump

> [[00-START-HERE|시작 안내]] · [[Q12-concurrency-and-memory-model|Q12 동시성과 메모리 모델]] · [[tool-jvm|JVM 도구 안내]]

## 왜

동시성 장애는 “스레드를 썼다”만으로 설명되지 않습니다. Java Memory Model(JMM)의 happens-before는 어떤 값의 가시성을 보장하는지 설명하고, 원자성은 복합 연산이 중간에 끼어들 수 있는지 설명합니다. 운영 진단에서는 그 의미 모델과 thread dump라는 한 시점의 실행 관찰을 함께 사용하되, dump 하나로 전체 원인을 단정하지 않습니다.

## 읽을 곳

- [JLS §17.4 Memory Model](https://docs.oracle.com/javase/specs/jls/se25/html/jls-17.html#jls-17.4) · [§17.4.5 happens-before](https://docs.oracle.com/javase/specs/jls/se25/html/jls-17.html#jls-17.4.5)
- [JLS §17.4.4 Synchronization Order](https://docs.oracle.com/javase/specs/jls/se25/html/jls-17.html#jls-17.4.4) · [JLS §15.26.2 Compound Assignment](https://docs.oracle.com/javase/specs/jls/se25/html/jls-15.html#jls-15.26.2)
- [`AtomicInteger` API](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/concurrent/atomic/AtomicInteger.html) · [`CountDownLatch` API](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/concurrent/CountDownLatch.html)
- [`jcmd` 명령과 `Thread.print`](https://docs.oracle.com/en/java/javase/25/docs/specs/man/jcmd.html)

## 예측 먼저

저장소 밖의 개인 비공개 보관함에 `Q17 가설`을 만들고, 각 실험 실행 전에 해당 항목만 예측합니다.

| 항목 | 묻는 것 | 내 예측 / 근거 |
|---|---|---|
| JVM 1 | volatile flag를 읽은 뒤 plain payload를 읽을 때 어떤 순서 관계가 성립할까? | |
| JVM 2 | `volatile int`에 `++`를 반복하면 가시성·원자성 각각 무엇을 보장할까? `AtomicInteger`와 차이는? | |
| JVM 3 | `CountDownLatch.await()`에서 대기 중인 스레드를 `Thread.print`가 어떤 상태·스택으로 관찰하게 할까? | |

## 실험 A — publication과 happens-before

비공개 실습 복사본에서 아래 파일을 직접 입력하고, 첫 파일은 `labs/jvm/scratch/q17/VisibilityProbe.java`에 저장합니다. `ready`를 한 번만 `false`에서 `true`로 전환하는 프로그램입니다.

```bash
mkdir -p labs/jvm/scratch/q17/classes
```

```java
package journey.q17;

public final class VisibilityProbe {
  private static int payload;
  private static volatile boolean ready;

  public static void main(String[] args) throws InterruptedException {
    Thread reader = new Thread(() -> {
      while (!ready) {
        Thread.onSpinWait();
      }
      System.out.println("payload=" + payload);
    }, "q17-reader");

    Thread writer = new Thread(() -> {
      payload = 42;
      ready = true;
    }, "q17-writer");

    reader.start();
    writer.start();
    writer.join();
    reader.join();
  }
}
```

실행 전에 plain write, volatile write, volatile read, plain read, `join()` 사이의 관계를 순서도로 적습니다. 다음 명령으로 컴파일·실행한 뒤 JLS 문장의 어떤 관계가 이 코드에 적용되는지 설명합니다.

```bash
javac -d labs/jvm/scratch/q17/classes labs/jvm/scratch/q17/VisibilityProbe.java
java -cp labs/jvm/scratch/q17/classes journey.q17.VisibilityProbe
```

## 실험 B — volatile과 복합 연산

`CounterProbe.java`를 `labs/jvm/scratch/q17/CounterProbe.java`에 직접 입력합니다. 이 실험은 동시에 접근하는 두 필드를 비교하되, 특정 실행에서 두 결과가 반드시 달라진다고 가정하지 않습니다.

```java
package journey.q17;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

public final class CounterProbe {
  private static final int ITERATIONS = 200_000;
  private static volatile int volatileCounter;
  private static final AtomicInteger atomicCounter = new AtomicInteger();

  public static void main(String[] args) throws InterruptedException {
    CountDownLatch start = new CountDownLatch(1);
    Runnable increment = () -> {
      try {
        start.await();
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        return;
      }
      for (int i = 0; i < ITERATIONS; i++) {
        volatileCounter++;
        atomicCounter.incrementAndGet();
      }
    };

    Thread first = new Thread(increment, "q17-first");
    Thread second = new Thread(increment, "q17-second");
    first.start();
    second.start();
    start.countDown();
    first.join();
    second.join();

    System.out.println("volatile=" + volatileCounter);
    System.out.println("atomic=" + atomicCounter.get());
  }
}
```

실행 전 `volatileCounter++`를 읽기·계산·쓰기로 분해해 적습니다. 같은 프로세스에서 여러 번 실행해 결과와 차이를 기록하되, 일치한 실행이 원자성을 입증하는지 따로 답합니다.

```bash
javac -d labs/jvm/scratch/q17/classes labs/jvm/scratch/q17/CounterProbe.java
java -cp labs/jvm/scratch/q17/classes journey.q17.CounterProbe
```

## 실험 C — thread dump를 실행 문맥으로 읽기

`ThreadDumpProbe.java`를 `labs/jvm/scratch/q17/ThreadDumpProbe.java`에 입력하고 실행합니다. worker thread는 latch에서 기다리고, Enter 입력 후 프로그램이 종료되도록 구성했습니다.

```java
package journey.q17;

import java.util.Scanner;
import java.util.concurrent.CountDownLatch;

public final class ThreadDumpProbe {
  public static void main(String[] args) throws InterruptedException {
    CountDownLatch release = new CountDownLatch(1);
    Thread worker = new Thread(() -> {
      try {
        release.await();
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
    }, "q17-waiter");
    worker.setDaemon(true);
    worker.start();
    while (worker.getState() != Thread.State.WAITING) {
      Thread.onSpinWait();
    }
    System.out.println("pid=" + ProcessHandle.current().pid());
    new Scanner(System.in).nextLine();
  }
}
```

터미널 A에서 프로그램을 컴파일하고 실행합니다. 출력된 PID를 기록하고, 프로그램이 Enter 입력을 기다리는 동안 터미널 A를 그대로 둡니다.

```bash
javac -d labs/jvm/scratch/q17/classes labs/jvm/scratch/q17/ThreadDumpProbe.java
java -cp labs/jvm/scratch/q17/classes journey.q17.ThreadDumpProbe
```

터미널 B를 열고, A에서 출력된 숫자 PID를 실제 값으로 대입합니다. 예시 숫자를 바꾸며 `<PID>`를 그대로 입력하지 않습니다. 결과 파일은 개인 실습 복사본의 scratch 디렉터리에 남깁니다. 여기서는 JVM을 다시 실행하지 않고, 터미널 A에서 이미 대기 중인 프로세스만 조회합니다.

```bash
PID=12345
jcmd "$PID" Thread.print -l > labs/jvm/scratch/q17/thread-dump.txt
```

스레드 이름·상태·stack frame을 연결해 읽고, 대기 중인 스레드와 deadlock 증거를 구분합니다. 관찰이 끝나면 터미널 A로 돌아가 Enter를 눌러 실험 프로세스를 끝냅니다. thread dump는 한 시점의 snapshot이며 이후 상태 변화나 애플리케이션 전체의 진행 가능성을 단독으로 증명하지 않습니다.

## 완료 조건과 다음 단계

- [ ] `VisibilityProbe`의 관계를 JLS §17.4.5의 happens-before 문장으로 설명함
- [ ] `volatile`의 가시성과 `++`의 복합 동작을 구별하고 `AtomicInteger`의 역할을 설명함
- [ ] thread dump의 스레드 상태·호출 경로를 기록하고 snapshot 한계를 적음
- [ ] 결과가 달랐거나 같았던 이유를 새 입력 조건으로 다시 예측함

다음에는 Q12의 Java `join()` 관계, 이 카드의 JMM, 그리고 Q18의 C++ data race·atomic 규칙을 각 언어의 공식 메모리 모델에 따라 비교합니다. 한 언어의 결과를 다른 언어의 보장으로 옮기지 않습니다.