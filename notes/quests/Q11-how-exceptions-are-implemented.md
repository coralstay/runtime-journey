---
type: quest
id: Q11
status: planned
runtimes: [jvm, cpython, llvm]
---
# Q11 예외는 어떻게 구현되나

> [[00-START-HERE|Home]] · 전체 카드는 계획 단계입니다. 아래 첫 실험은 Java class-file의 예외 처리 metadata를 관찰합니다.

## 질문
예외 테이블은 어떻게 생겼고, 예외가 없을 때 비용은 얼마인가?

## 첫 따라 하기 — `try`의 class-file 표현

### 실행 전에 생각하기
`try`/`catch`가 있는 메서드에서 예외 처리 범위와 handler 위치가 바이트코드 명령만으로 드러날지 예측합니다. `javap -c`와 `javap -v` 중 어느 출력이 추가 구조를 보여 줄지도 적습니다.

### 직접 입력하고 관찰하기
먼저 `mkdir -p labs/jvm/scratch/q11`을 실행한 뒤 `ExceptionProbe.java`를 직접 만듭니다.

```java
package journey.q11;

public class ExceptionProbe {
  public static int parse(String text) {
    try {
      return Integer.parseInt(text);
    } catch (NumberFormatException exception) {
      return 0;
    }
  }
}
```

클래스를 컴파일한 뒤 두 명령의 결과를 각각 기록합니다.

```bash
mkdir -p labs/jvm/scratch/q11/classes
javac -g:none -d labs/jvm/scratch/q11/classes labs/jvm/scratch/q11/ExceptionProbe.java
javap -classpath labs/jvm/scratch/q11/classes -c journey.q11.ExceptionProbe
javap -classpath labs/jvm/scratch/q11/classes -c -v journey.q11.ExceptionProbe
```

예측 표에 handler의 시작·끝·대상 위치를 기록하고 [JVMS §4.7.3](https://docs.oracle.com/javase/specs/jvms/se25/html/jvms-4.html#jvms-4.7.3)의 `exception_table`과 대조합니다. class-file 구조는 Java 언어 의미나 모든 JVM 구현의 내부 비용과 같지 않습니다.

### 기록하고 비틀기
- `catch`를 제거하거나 범위를 한 줄 바꿔 class-file 표가 어떻게 달라질지 먼저 예측합니다.
- Python의 `dis`/`co_exceptiontable`은 다음 비교 후보로 둡니다. C의 오류 반환은 Java 예외와 같은 언어 기능이 아닙니다.
- 예외가 없을 때의 비용과 실제 최적화는 이 바이트코드 관찰만으로 결론 내리지 않습니다.

## 후속 질문 후보 (계획)
- Java `try` 블록에 catch 절을 추가하면 class-file의 어떤 구조가 달라질까? [JVMS §4.7.3](https://docs.oracle.com/javase/specs/jvms/se25/html/jvms-4.html#jvms-4.7.3)의 exception table과 `javap -v`를 비교한다.
- Python에서 예외가 발생하지 않은 호출과 발생한 호출을 측정할 때 어떤 조건을 고정해야 할까? [Python `timeit`](https://docs.python.org/3.14/library/timeit.html)과 해당 버전의 `dis` 문서를 참고한다.
- LLVM의 `invoke`가 등장한다면 일반 반환과 예외 경로를 어떻게 구분할까? [LLVM `invoke`](https://llvm.org/docs/LangRef.html#invoke-instruction)를 보고 C의 모든 호출에 예외 처리가 있다고 가정하지 않는다.

## 심화 읽을 곳과 도구 (계획)
JVMS §2.10, §3.12, exception_table · CPython 3.11+ `co_exceptiontable` · LangRef `invoke`/`landingpad`
