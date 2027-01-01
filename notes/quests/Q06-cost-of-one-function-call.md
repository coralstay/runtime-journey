---
type: quest
id: Q06
status: planned
runtimes: [jvm, cpython, llvm]
---
# Q06 함수 호출 한 번의 비용

> [[00-START-HERE|Home]] · 전체 카드는 계획 단계입니다. 아래 실험은 세 실행 경로에서 호출 표현을 관찰하며, 성능 측정은 하지 않습니다.

## 질문
함수 호출 하나가 JVM·CPython·C/Clang 실행 경로에서 어떻게 처리되는가? 프레임, 인자 전달, 반환은 어떤 규격·구현 계층에서 달라지는가?

## 첫 따라 하기 — 한 단계 감싼 호출

### 실행 전에 생각하기
세 언어에서 `outer`가 `inner`를 호출할 때 소스만 보고 단정할 수 있는 것과 바이트코드·IR을 봐야 하는 것을 구분해 씁니다. 각 경로에서 호출이 어떤 표기로 보일지 미리 예측합니다.

### 직접 입력하고 관찰하기
아래 파일들을 직접 만듭니다. 경로가 아직 없다면 먼저 아래 명령으로 디렉터리만 만듭니다.

```bash
mkdir -p labs/jvm/src/main/java/journey/q06 labs/cpython/q06 labs/llvm/q06
```

`labs/jvm/src/main/java/journey/q06/CallProbe.java`:

```java
package journey.q06;

public final class CallProbe {
  private CallProbe() {}

  public static int inner(int value) { return value * 2; }
  public static int outer(int value) { return inner(value); }
}
```

`labs/cpython/q06/call_probe.py`:

```python
def inner(value):
    return value * 2


def outer(value):
    return inner(value)
```

`labs/llvm/q06/call_probe.c`:

```c
static int inner(int value) { return value * 2; }
int outer(int value) { return inner(value); }
```

코드를 직접 입력한 뒤 관찰 명령을 하나씩 실행합니다.

```bash
make javap C=journey.q06.CallProbe
make dis F=labs/cpython/q06/call_probe.py
make ir F=labs/llvm/q06/call_probe.c O=-O0
make ir F=labs/llvm/q06/call_probe.c O=-O2
```

각 도구가 실제로 보여 주는 호출 관련 명령·표현을 기록합니다. `-O0`와 `-O2`의 차이는 해당 Clang/LLVM 빌드와 옵션의 산출물입니다. 호출 명령의 존재만으로 wall-clock 비용을 알 수 없으므로 이 실험에서 속도 순위를 만들지 않습니다.

### 기록하고 비틀기
- Java 바이트코드, CPython bytecode, LLVM IR의 호출 표시를 서로 다른 계층으로 분류합니다.
- `inner`를 같은 파일의 별도 컴파일 단위로 옮긴 뒤 C 최적화 산출물이 어떻게 달라질지 예측합니다. C의 `static` 범위도 함께 확인합니다.
- 호출 규약, stack frame, inline 여부, 통계적으로 유효한 성능 측정은 이 첫 실험에서 다루지 않습니다.

## 후속 질문 후보 (계획)
- Java의 static 메서드와 인스턴스 메서드 호출에는 어떤 정보가 필요할까? [JVMS §2.6](https://docs.oracle.com/javase/specs/jvms/se25/html/jvms-2.html#jvms-2.6)과 §6.5의 호출 명령을 읽는다.
- CPython 함수 호출을 반복했을 때 `dis`의 기본 출력과 adaptive 출력은 무엇을 각각 보여 줄까? [Python `dis`](https://docs.python.org/3.14/library/dis.html)의 `adaptive` 설명을 확인한다.
- Clang의 최적화 전후에 작은 함수 호출이 그대로 남을까? [LLVM `call`](https://llvm.org/docs/LangRef.html#call-instruction)과 IR을 비교하고, 호출 유무만으로 소요 시간을 단정하지 않는다.

## 심화 읽을 곳과 도구 (계획)
JVMS §2.6, `invokestatic`/`invokevirtual` · CPython `CALL`과 특수화 · LangRef `call`, `tail` · `python -m timeit`, `dis(adaptive=True)`
