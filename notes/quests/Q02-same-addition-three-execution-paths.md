---
type: quest
id: Q02
status: todo
runtimes: [jvm, cpython, llvm]
---
# Q02 같은 덧셈, 세 실행 경로

> [[00-START-HERE|Home]] · 이전 [[Q01-build-tools-make-gradle-uv|Q01 빌드 도구 Make Gradle uv]] · 다음 [[Q03-evaluation-order|Q03 평가 순서]]

## 왜
같은 모양의 `a + b`를 Java/JVM, Python/CPython, C/Clang의 세 실행 경로에서 비교합니다. 각 경로에서 소스 연산이 바이트코드나 LLVM IR에 어떻게 표현되는지, 그리고 계산의 의미가 어디서 정해지는지 살펴봅니다.
Java와 Python의 언어 규칙, JVM class-file 바이트코드 규격, CPython의 버전별 bytecode, C의 표준 의미, LLVM IR의 명세는 서로 다른 층위입니다. 결과를 이미 안다고 느끼는 곳일수록 예측을 구체적으로(명령 이름, 개수, 순서까지) 적어 봅니다. `javap`, `dis`, LLVM IR은 같은 종류의 산출물이 아닙니다.

## 읽을 곳 (틀린 예측이 나오면)
| 실행 경로 | 규범 문서 또는 구현 문서 | 지도 |
|---|---|---|
| JVM | [JVMS SE 25](https://docs.oracle.com/javase/specs/) §2.6.1, §2.11.1, §6.5; [JLS SE 25](https://docs.oracle.com/javase/specs/) §15.18.2 | [[jvms-ch02]], [[jvms-ch06]], [[jls-ch15]] |
| CPython | [Python 3.14 `dis` module](https://docs.python.org/3.14/library/dis.html); Python language reference §6.5 | [[pyref-ch06]], [[cpython-map]] |
| C / LLVM | [LLVM LangRef](https://llvm.org/docs/LangRef.html); [C23 draft N3220](https://www.open-std.org/jtc1/sc22/wg14/www/docs/n3220.pdf) §6.5 | [[llvm-map]] |

JLS·JVMS·Python 언어 참조·C 표준은 각 언어/가상 머신의 규칙을 정의합니다. 반면 CPython `dis`와 Clang이 출력한 LLVM IR은 특정 구현·버전·옵션에서 관찰한 결과입니다. 최적화 수준, 바이트코드 명령 이름, IR 명령 개수, 피연산자 표기는 그 자체로 언어 표준의 보장이 아닙니다.

## 0. 타이핑 전에
IntelliJ에서 Vim 방식으로 타이핑하려면 [[tool-ideavim]]의 Dot Formula와 편집 절차를 선택적으로 참고합니다.

1. 저장소 밖의 개인 비공개 보관함에 `Q02 가설` 노트를 만듭니다. `notes/_templates/hypothesis.md`는 형식 참고용이며, 개인 예측을 공개 작업 복사본에 저장하지 않습니다. `quest`에는 Q02 카드 제목이나 공개 카드 URL을 적습니다.
2. **내 모델**: "JVM은 덧셈을 어떤 명령 몇 개로 하나, CPython은, clang은"을 지금 아는 만큼 적습니다.
3. 아래 H를 예측 표에 옮깁니다. **명령 이름은 철자까지** 적어 봅니다.

| H | 실행 경로 | 상황 |
|---|---|---|
| H1 | JVM | `static int add(int a, int b) { return a + b; }`의 바이트코드 명령 목록 |
| H2 | JVM | 같은 모양의 `long` 버전 명령 목록 (지역 변수 번호까지) |
| H3 | JVM | `add(Integer.MAX_VALUE, 1)`의 값 |
| H4 | CPython | `def add(a, b): return a + b`의 명령 이름 목록 |
| H5 | CPython | `BINARY_OP` 옆에 붙는 표시(`argrepr`) |
| H6 | CPython | `add(2**63 - 1, 1)`의 값 |
| H7 | CPython | `add("a", "b")`의 값. 바이트코드는 H4와 같은가? |
| H8 | LLVM | `-O0` IR에 `add nsw i32`가 있나? |
| H9 | LLVM | `-O0` IR의 `alloca` 개수 |
| H10 | LLVM | `-O2` IR의 `alloca` 개수 |
| H11 | LLVM | `-O2` IR에 `add nsw i32 %a, %b`가 그 순서 그대로 있나? |

## 질문을 더 만드는 법
아래는 같은 소스 연산에서 한 조건만 바꿔 후속 가설을 세우는 후보입니다. `javap`·`dis`·IR의 출력이 달라졌다는 사실과 언어의 의미가 달라졌다는 주장은 분리해 기록합니다.

- Java의 `int` 메서드와 `long` 메서드에 경계 입력을 주면 값 비교와 class-file 명령 관찰은 각각 무엇을 말해 줄까? 언어 규칙은 [JLS SE 25 §4.2.2](https://docs.oracle.com/javase/specs/jls/se25/html/jls-4.html#jls-4.2.2), 명령 규격은 JVMS §6.5에서 따로 확인하세요.
- Python에서 숫자 대신 `__add__`를 정의한 객체를 넘기면 동일한 `BINARY_OP` 관찰만으로 어떤 동작까지 설명할 수 있을까? 호출 추적을 추가하고 [Python 언어 참조 §6.5](https://docs.python.org/3.14/reference/expressions.html#binary-arithmetic-operations), [데이터 모델의 numeric emulation](https://docs.python.org/3.14/reference/datamodel.html#emulating-numeric-types), 구현의 `dis` 출력을 대조하세요.
- C의 signed 덧셈에서 입력을 경계 밖으로 바꾸면 LLVM IR을 보고도 실행 결과를 약속할 수 있을까? C23 draft N3220 §6.5와 LLVM LangRef의 `add`/`nsw` 항목을 읽고, 별도 unsigned 실험과 무엇이 다른지 적으세요.
- `javap -c`, `dis`, LLVM IR 중 어느 출력이 소스 언어의 규칙이고 어느 것이 특정 컴파일러·버전·옵션의 관찰일까? 각 출력에 실행 환경과 옵션을 붙여 다시 분류하세요.

## 1. 따라 치기: JVM
파일: `labs/jvm/src/main/java/journey/q02/Add.java`
```java
package journey.q02;

/** Q02 같은 덧셈, 세 실행 경로. */
public final class Add {
  private Add() {}

  public static int add(int a, int b) {
    return a + b;
  }

  public static long addLong(long a, long b) {
    return a + b;
  }
}
```

파일: `labs/jvm/src/test/java/journey/q02/AddTest.java`
```java
package journey.q02;

import static java.lang.classfile.Opcode.*;
import static journey.support.Bytecode.opcodesOf;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 빈칸 자리에 내 예측을 쓴다. 명령은 ILOAD_0 처럼 대문자 이름으로. 비교 실패 전 실행 오류를 확인한다. */
class AddTest {

  @Test
  @DisplayName("H1 int 덧셈의 바이트코드")
  void h1() throws IOException {
    assertEquals(List.of(___), opcodesOf(Add.class, "add"));
  }

  @Test
  @DisplayName("H2 long 덧셈의 바이트코드")
  void h2() throws IOException {
    assertEquals(List.of(___), opcodesOf(Add.class, "addLong"));
  }

  @Test
  @DisplayName("H3 MAX_VALUE + 1")
  void h3() {
    assertEquals(___, Add.add(Integer.MAX_VALUE, 1));
  }
}
```

## 2. 따라 치기: CPython
파일: `labs/cpython/q02/add.py`
```python
"""Q02 같은 덧셈, 세 실행 경로."""


def add(a, b):
    return a + b
```

파일: `labs/cpython/tests/test_q02_add.py`
```python
"""Q02. 빈칸 자리에 내 예측을 쓴다. 비교 실패 전 실행 오류를 확인한다."""

from q02.add import add
from support.bytecode import instructions, opnames


def test_q02_h4_bytecode():
    assert opnames(add) == [___]  # H4 문자열 목록


def test_q02_h5_binary_op_argrepr():
    binop = next(i for i in instructions(add) if i.opname == "BINARY_OP")
    assert binop.argrepr == ___  # H5


def test_q02_h6_no_overflow():
    assert add(2**63 - 1, 1) == ___  # H6


def test_q02_h7_same_code_other_type():
    before = opnames(add)
    assert add("a", "b") == ___  # H7 값
    assert (opnames(add) == before) == ___  # H7 기본 bytecode 표시가 같은가?
```

## 3. 따라 치기: C → LLVM IR
파일: `labs/llvm/q02/add.c`
```c
/* Q02 같은 덧셈, 세 실행 경로. */
int add(int a, int b) { return a + b; }
```

파일: `labs/llvm/tests/test_q02_add_ir.py`
```python
"""Q02. ir(파일, 최적화) 는 clang 이 만든 LLVM IR 문자열이다 (conftest.py). 빈칸에 내 예측."""


def test_q02_h8_add_nsw(ir):
    assert ("add nsw i32" in ir("q02/add.c", "-O0")) == ___  # H8


def test_q02_h9_alloca_at_O0(ir):
    assert ir("q02/add.c", "-O0").count("alloca") == ___  # H9


def test_q02_h10_alloca_at_O2(ir):
    assert ir("q02/add.c", "-O2").count("alloca") == ___  # H10


def test_q02_h11_operand_order_at_O2(ir):
    assert ("add nsw i32 %a, %b" in ir("q02/add.c", "-O2")) == ___  # H11
```

## 4. 돌리고 판정하기
```bash
make q Q=02
make javap C=journey.q02.Add               # H1, H2 를 눈으로
make dis   F=labs/cpython/q02/add.py       # H4, H5
make ir    F=labs/llvm/q02/add.c           # H8, H9
make ir    F=labs/llvm/q02/add.c O=-O2     # H10, H11
```
- **초록**: 이번 도구 버전·옵션·실험 조건에서 예측이 살아남은 것입니다. 규범 문서가 보장하는 내용인지, 단지 구현 출력이 일치한 것인지 구분해 원문에서 근거를 찾습니다.
- **값 비교 실패**: 먼저 입력한 소스가 컴파일되고 테스트가 정상 실행됐는지 확인합니다. 정상 실행된 비교의 expected(내 예측)와 actual(실제)을 가설 노트에 옮기고 ✗ 표시합니다. **고치기 전에** "어긋난 곳"과 "고친 모델"을 쓰고, 테스트 값은 `// H2 예측 … → 실제 …` 흔적을 남기며 고칩니다.

## 5. 비틀어 보기
- `add`를 인스턴스 메서드로 바꾸면 H1의 지역 변수 번호는? (JVMS §2.6.1)
- `a + b`를 `a + 1`로 바꾸면 JVM은 `iconst_1`? `bipush`? CPython은 `BINARY_OP`가 그대로일까? `a + 1000000`이면?
- `add(1, 2)`를 수천 번 부른 뒤 `dis.dis(add, adaptive=True)`를 보면 `BINARY_OP`가 바뀔까? (→ [[Q09-observing-jit|Q09 JIT 관찰]] 예고)
- `unsigned` 덧셈이면 `nsw`가 남을까? `-fwrapv`를 주면? (→ [[Q04-integer-overflow|Q04 정수가 넘치면]] 예고)
- `opt -passes=mem2reg`를 `-O0` IR에 걸면 H9의 `alloca`는? ([[tool-llvm]]의 `-disable-O0-optnone` 참고)

## 완료 조건
- [ ] `make q Q=02` 통과, 빈칸 없음
- [ ] 개인 비공개 보관함의 `Q02 가설`에 verdict를 판정하고, 틀린 H마다 "고친 모델"을 기록
- [ ] 틀린 예측에서 출발한 개인 코넬 노트 (예: `jvms-2.6.1`, `cpython-binary-op`, `llvm-add`)
- [ ] 개인 보관함에 **세 실행 경로를 잇는** zettel 1개 이상. 구현 세부가 아니라 비교 가능한 의미 규칙이나 그 차이를 주장으로 씁니다.
- [ ] 지도에서 읽은 절 체크

## 회고
