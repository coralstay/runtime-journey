---
type: quest
id: Q16
status: todo
runtimes: [jvm]
---
# Q16 JVM 메모리 진단과 JFR

> [[00-START-HERE|시작 안내]] · [[Q10-gc-and-memory|Q10 GC와 메모리 관찰]] · [[tool-jvm|JVM 도구 안내]]

## 왜

운영 JVM의 메모리 문제는 `OutOfMemoryError`만 보는 것으로 진단되지 않습니다. 객체 도달 가능성, heap의 사용량·commit 상태, GC 활동, native memory와 프로세스 RSS는 서로 다른 관찰 대상입니다. 이 카드는 작은 프로세스를 직접 만들어 `jcmd`와 Java Flight Recorder(JFR)로 관찰하는 기본 조사 절차를 연습합니다. 운영 프로세스에 진단 명령을 실행하거나 이 실험에서 얻은 수치를 성능 기준으로 삼지 않습니다.

이 실험은 특정 JDK 25 HotSpot 실행의 관찰입니다. GC 시점·heap 크기·RSS 값을 Java 언어 또는 JVM 규격의 보장으로 해석하지 않습니다.

## 읽을 곳

- [JVMS §2.5.3 Heap](https://docs.oracle.com/javase/specs/jvms/se25/html/jvms-2.html#jvms-2.5.3) — JVM 명세가 규정하는 heap의 추상적 역할
- [Java Flight Recorder 사용 안내](https://docs.oracle.com/en/java/javase/25/jfapi/flight-recorder-configurations.html) · [`jfr` 명령](https://docs.oracle.com/en/java/javase/25/docs/specs/man/jfr.html)
- [`jcmd` 명령](https://docs.oracle.com/en/java/javase/25/docs/specs/man/jcmd.html) — 같은 호스트의 특정 JVM에 진단 명령을 전달하는 도구
- [Native Memory Tracking](https://docs.oracle.com/en/java/javase/25/vm/native-memory-tracking.html) — 실행 시 활성화해야 하는 HotSpot 추적 기능

## 예측 먼저

저장소 밖의 개인 비공개 보관함에 `Q16 가설`을 만들고, 각 단계 직전에 그 질문의 예측과 근거만 적습니다. 명령 출력은 예측을 기록한 뒤 직접 관찰합니다.

| 항목 | 묻는 것 | 내 예측 / 근거 |
|---|---|---|
| JVM 1 | 어떤 참조가 목록의 `byte[]` 객체를 살려 두며, 목록을 비운 직후 수거가 보장된다고 말할 수 있을까? | |
| JVM 2 | 목록을 채우고 비운 전후에 heap의 used·committed 값과 native memory 관찰은 어떻게 달라질까? | |
| JVM 3 | `jcmd GC.run` 요청 뒤에도 값·JFR event·프로세스 RSS를 같은 의미의 지표로 해석할 수 있을까? | |
| JVM 4 | JFR `profile` recording에서 어떤 종류의 allocation·GC 사건을 볼 수 있고, 표본 기록은 무엇을 빠뜨릴 수 있을까? | |

## 실험 A — 참조 수명과 heap 관찰

### 직접 입력하기

비공개 실습 복사본의 저장소 루트에서 디렉터리를 만들고 코드를 `labs/jvm/scratch/q16/HeapProbe.java`에 직접 입력합니다. 이 코드는 한 번에 약 8 MiB의 배열을 만들고, Enter 입력 사이에 프로세스를 유지합니다.

```bash
mkdir -p labs/jvm/scratch/q16/classes
```

```java
package journey.q16;

import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public final class HeapProbe {
  private static final List<byte[]> retained = new ArrayList<>();
  private static final Scanner input = new Scanner(System.in);

  private static void checkpoint(String name) {
    System.out.println("checkpoint=" + name);
    input.nextLine();
  }

  public static void main(String[] args) {
    System.out.println("pid=" + ProcessHandle.current().pid());
    checkpoint("empty");
    for (int i = 0; i < 32; i++) {
      retained.add(new byte[256 * 1024]);
    }
    checkpoint("retained");
    retained.clear();
    checkpoint("released");
  }
}
```

### 실행하고 관찰하기

터미널 A에서 컴파일하고 실행합니다. `NativeMemoryTracking`은 선택 관찰을 위해 JVM 시작 때 켭니다.

```bash
javac -d labs/jvm/scratch/q16/classes labs/jvm/scratch/q16/HeapProbe.java
java -XX:NativeMemoryTracking=summary -cp labs/jvm/scratch/q16/classes journey.q16.HeapProbe
```

터미널 A가 출력한 숫자 PID를 터미널 B의 `PID` 변수에 복사합니다. 아래 예시 숫자를 실제 출력으로 바꿉니다. 같은 사용자 계정의 **위 프로세스에만** 명령을 보내고, 시스템의 다른 Java 프로세스를 임의로 지정하지 않습니다.

```bash
PID=12345
jcmd -l
jcmd "$PID" GC.heap_info
jcmd "$PID" VM.native_memory summary
ps -o pid=,rss=,command= -p "$PID"
jcmd "$PID" JFR.start name=q16 settings=profile duration=120s filename=labs/jvm/scratch/q16/heap.jfr
```

프로그램이 각 checkpoint에서 기다릴 때마다 `GC.heap_info`, `VM.native_memory summary`, `ps`를 실행해 같은 시점의 관찰값을 기록하고, 터미널 A에서 Enter를 눌러 다음 단계로 이동합니다. macOS `ps`의 `rss`는 process resident set 관찰이며 JVM heap 사용량과 같은 값이 아닙니다. 참조를 지운 뒤에는 `jcmd "$PID" GC.run`을 한 번 요청하고 다시 관찰합니다. `GC.run`은 GC를 요청하는 진단 명령일 뿐, 특정 시점의 수거나 RSS 감소를 보장하지 않습니다. recording이 끝난 뒤 JFR을 요약합니다.

```bash
jfr summary labs/jvm/scratch/q16/heap.jfr
jfr print --events jdk.GarbageCollection,jdk.GCHeapSummary,jdk.ObjectAllocationSample labs/jvm/scratch/q16/heap.jfr
```

### 기록하고 해석하기

- checkpoint별 heap 사용량·commit 값, NMT 항목, JFR event와 측정 시각을 나란히 기록합니다. 가능하면 관찰 전후의 JVM 옵션·JDK 버전도 기록합니다.
- JFR `profile`의 allocation event는 표본·설정에 영향을 받으며 모든 allocation의 장부가 아닙니다. JFR 기록은 실행에 관측 비용을 추가합니다.
- NMT는 JVM 시작 시 활성화해야 하고 자체 비용이 있습니다. NMT가 다루지 않는 native allocation이나 운영체제 RSS를 JVM heap에 더해 같은 지표로 만들지 않습니다.
- `clear()`는 애플리케이션 참조를 제거하지만 수거 시점·heap 반환·RSS 감소를 보장하지 않습니다. 살아 있는 다른 참조와 GC 정책도 확인합니다.

## 실험 B — 진단 기록을 읽기

실험 A의 JFR file에서 `jfr summary`와 선택한 event 출력의 차이를 먼저 예상합니다. 그다음 다음 질문을 하나씩 원문과 대조합니다.

1. heap의 사용량, committed, 최대 크기가 각각 무엇을 나타내는가?
2. allocation sampling, GC event, heap summary 중 어떤 것은 사건 기록이고 어떤 것은 시점의 통계인가?
3. RSS가 그대로인데 heap 사용량이 줄었다면 어떤 계층들을 확인해야 하는가?
4. `jcmd GC.heap_info`가 보여 주지 않는 native memory를 어떤 조건에서 NMT로 보완할 수 있는가?

## 다음 실험

- 동일한 작은 프로그램에서 allocation 크기나 참조 유지 시간을 한 가지씩 바꾸고, JFR 설정과 관찰 비용을 비교합니다. 단일 실행의 시간·RSS를 성능 결론으로 쓰지 않습니다.
- GC 종류, heap sizing, container memory limit, class metadata, thread stack, direct buffer는 각각 별도 실험으로 확장합니다.
- JFR의 컴파일·인라이닝 event와 Q09의 JIT 관찰은 별도 가설로 연결합니다. 하나의 recording이 원인 자체를 증명한다고 가정하지 않습니다.

## 완료 조건

- [ ] 각 checkpoint의 예측과 측정 지표를 개인 기록에 분리해 적음
- [ ] JFR recording을 만들고 `jfr summary`와 선택 event를 읽음
- [ ] heap·NMT·RSS가 서로 다른 계층임을 공식 문서 문장으로 설명함
- [ ] GC 요청이 특정 시점의 수거나 메모리 반환을 보장하지 않는 이유를 고친 모델로 작성함