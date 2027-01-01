---
type: quest
id: Q03
status: todo
runtimes: [jvm, cpython, llvm]
---
# Q03 평가 순서

> [[00-START-HERE|Home]] · 이전 [[Q02-same-addition-three-execution-paths|Q02 같은 덧셈, 세 실행 경로]] · 다음 [[Q04-integer-overflow|Q04 정수가 넘치면]]

## 왜
"식은 왼쪽부터 평가된다"는 직관을 대입, 복합 대입, 예외, null, 배열, 호출, 객체 생성 사례로 나눠 시험합니다. 한 가지 규칙을 모든 문맥에 일반화하지 말고, 각 실험 항목의 예측을 먼저 기록한 뒤 해당 언어 명세의 관련 절을 확인합니다.
Python의 표현식 평가, 단순 대입문, 증강 대입은 별도의 규칙 항목으로 정의되어 있습니다. C 표준에서 `sequenced`, `unsequenced`, unspecified evaluation order, `unspecified behavior`, `undefined behavior`는 서로 바꾸어 쓸 수 있는 말이 아닙니다. 이 카드의 C 사례에서는 컴파일러 경고, 표준이 보장하는 범위, 한 구현에서 관찰한 출력도 따로 판정합니다.
이 표본 몇 개로 각 언어의 모든 평가 규칙을 일반화하지 않습니다.

## 읽을 곳 (틀린 예측이 나오면, 실험 항목별)
| 실험 항목 | 원문 | 지도 |
|---|---|---|
| Java 1–3 | [JLS §15.7.1](https://docs.oracle.com/javase/specs/jls/se25/html/jls-15.html#jls-15.7.1) (Examples 15.7.1-1–3) | [[jls-ch15]] |
| Java 4 | [JLS §15.7.2](https://docs.oracle.com/javase/specs/jls/se25/html/jls-15.html#jls-15.7.2) (Example 15.7.2-1) | |
| Java 5 | [JLS §15.7.3](https://docs.oracle.com/javase/specs/jls/se25/html/jls-15.html#jls-15.7.3) | |
| Java 6 | [JLS §15.7.4](https://docs.oracle.com/javase/specs/jls/se25/html/jls-15.html#jls-15.7.4) (Example 15.7.4-1) | |
| Java 7 | JLS §15.12.4.1, §15.12.4.4 (null 검사는 언제) | |
| Java 8, Java 9 | JLS §15.26.1 Simple Assignment, §15.26.2 Compound Assignment (배열 성분) | |
| Java 10 | JLS §15.9.4 Run-Time Evaluation of Class Instance Creation / JVMS §6.5 `new` | [[jvms-ch06]] |
| Python 1–8 | [PyRef §6.16 Evaluation order](https://docs.python.org/3.14/reference/expressions.html#evaluation-order), [§7.2 Assignment statements](https://docs.python.org/3.14/reference/simple_stmts.html#assignment-statements) and §7.2.1 Augmented assignment, §6.10 Comparisons, §6.2.7 Dictionary displays | [[pyref-ch06]], [[pyref-ch07]] |
| C 1–4 | [C23 working draft N3220](https://www.open-std.org/jtc1/sc22/wg14/www/docs/n3220.pdf) §§5.1.2.4, 6.5, 6.5.14 | [[llvm-map]] |

C 표준의 sequencing과 behavior category는 §5.1.2.4 및 §6.5에서 정의를 확인합니다. C 1의 경고 유무는 Clang 버전·경고 옵션의 관찰이며, 경고만으로 프로그램 의미를 판정하지 않습니다. C 2·C 4는 표준이 보장하는 범위와 해당 Clang/LLVM 산출물·실행 결과를 구분해 판정합니다.

## 0. 타이핑 전에
IntelliJ에서 Vim 방식으로 타이핑하려면 [[tool-ideavim]]을 참고할 수 있습니다. 편집 명령은 타이핑 도구일 뿐이며, H의 예측은 각자 먼저 적습니다.

1. 저장소 밖의 개인 비공개 보관함에 `Q03 가설` 노트를 만듭니다. `notes/_templates/hypothesis.md`는 형식 참고용이며, 개인 예측을 공개 작업 복사본에 저장하지 않습니다. `quest`에는 Q03 카드 제목이나 공개 카드 URL을 적습니다.
2. **내 모델**: 세 언어 각각 "식의 평가 순서"를 한 문단씩 적습니다. 특히 **대입의 왼쪽과 오른쪽 중 무엇이 먼저인지**, **null/None 검사가 언제인지**.
3. 아래 실험 항목을 예측 표에 옮겨 채웁니다. 순서를 묻는 항목은 **기록 순서 목록**으로 적습니다(예: `[a, b]`).

| 실험 항목 | 언어 / 경로 | 식 | 묻는 것 |
|---|---|---|---|
| Java 1 | Java | `i = 2; (i = 3) * i` | 값 |
| Java 2 | Java | `a = 9; a += (a = 3)` | 값 |
| Java 3 | Java | `j = 1; fail("left") / (j = right(2))` 뒤의 `j` | 값, 기록 |
| Java 4 | Java | `1 / (0 * loseBig())` | 어떤 예외 |
| Java 5 | Java | `a() + b() * c()` | 기록 |
| Java 6 | Java | `s = "going, "; concat3(s, s, s = "gone")` | 값 |
| Java 7 | Java | `target()`이 null일 때 `target().concat(arg())` | 기록 (NPE 직전까지) |
| Java 8 | Java | `array()`가 null일 때 `array()[index()] = rhs()` | 기록 (NPE 직전까지) |
| Java 9 | Java | `array()`가 null일 때 `array()[index()] += rhs()` | 기록 (NPE 직전까지) |
| Java 10 | Java | `new StringBuilder(arg())`의 첫 바이트코드 | 명령 |
| Python 1 | Python | `a() + b() * c()` | 기록 |
| Python 2 | Python | `obj()[key()] = value()` | 기록 |
| Python 3 | Python | `obj()`가 None일 때 `obj()[key()] = value()` | 기록 (TypeError 직전까지) |
| Python 4 | Python | `obj()`가 None일 때 `obj()[key()] += value()` | 기록 (TypeError 직전까지) |
| Python 5 | Python | `x = 9; x += (x := 3)` | 값 (Java 2와 비교) |
| Python 6 | Python | `func()(a(), b())` | 기록 |
| Python 7 | Python | `a() < b() < c()`가 참일 때와 첫 비교가 거짓일 때 | 기록 두 개 |
| Python 8 | Python | `{key(k): value(k) for k in [1]}` | 기록 |
| C 1 | C | `i = i++ + 1`에 Clang이 경고하나 (옵션 없이) | 예/아니오 |
| C 2 | C | `f() + g()`: `-O0` IR에서 `@f` 호출이 `@g`보다 앞인가 | 예/아니오 |
| C 3 | C | `f() && g()`: IR에 조건 분기(`br i1`)가 있나 | 예/아니오 |
| C 4 | C | `f() + g()`를 `-O2`로 빌드해 실행하면 찍히는 글자 | 출력 |

## 1. 따라 치기: JVM
도구 `journey.support.Trace`: 식 안에 `t.logInt("이름", 값)`을 끼우면 평가된 순서대로 이름이 쌓입니다. `t.fail("이름")`은 기록한 뒤 예외를 던집니다.

파일: `labs/jvm/src/main/java/journey/q03/EvaluationOrder.java`
```java
package journey.q03;

import journey.support.Trace;

/** Q03 평가 순서 (JLS §15.7). 메서드 하나 = 가설 하나. */
public final class EvaluationOrder {
  private EvaluationOrder() {}

  /** Java 1, Example 15.7.1-1 */
  public static int assignInLeft() {
    int i = 2;
    int j = (i = 3) * i;
    return j;
  }

  /** Java 2, Example 15.7.1-2 */
  public static int compoundSavesLeft() {
    int a = 9;
    a += (a = 3);
    return a;
  }

  /** Java 3, Example 15.7.1-3 */
  public static int leftAbrupt(Trace t) {
    int j = 1;
    try {
      int i = t.fail("left") / (j = t.logInt("right", 2));
    } catch (Exception e) {
      // 일부러 낸 예외
    }
    return j;
  }

  /** Java 4, Example 15.7.2-1 */
  public static int divideWaits(Trace t) throws Exception {
    int zero = 0;
    return 1 / (zero * t.fail("loseBig"));
  }

  /** Java 5: 우선순위와 평가 순서 */
  public static int precedence(Trace t) {
    return t.logInt("a", 1) + t.logInt("b", 2) * t.logInt("c", 3);
  }

  /** Java 6, Example 15.7.4-1 */
  public static String arguments() {
    String s = "going, ";
    return concat3(s, s, s = "gone");
  }

  private static String concat3(String a, String b, String c) {
    return a + b + c;
  }

  /** Java 7: null 수신 객체 */
  public static String nullReceiver(Trace t) {
    String target = null;
    return t.log("target", target).concat(t.log("arg", "x"));
  }

  /** Java 8: 배열이 null 인 단순 대입 */
  public static void arrayAssign(Trace t) {
    int[] arr = null;
    t.log("array", arr)[t.logInt("index", 0)] = t.logInt("rhs", 1);
  }

  /** Java 9: 배열이 null 인 복합 대입 */
  public static void arrayCompound(Trace t) {
    int[] arr = null;
    t.log("array", arr)[t.logInt("index", 0)] += t.logInt("rhs", 1);
  }

  /** Java 10: 객체 생성과 인자 */
  public static StringBuilder newThenArgs(Trace t) {
    return new StringBuilder(t.log("arg", "x"));
  }
}
```

파일: `labs/jvm/src/test/java/journey/q03/EvaluationOrderTest.java`
```java
package journey.q03;

import static java.lang.classfile.Opcode.*;
import static journey.support.Bytecode.opcodesOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.util.List;
import journey.support.Trace;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 빈칸 자리에 내 예측을 쓴다. 비교 실패 전 실행 오류를 확인하고, 수정 전 예측과 관찰값을 기록한다. */
class EvaluationOrderTest {

  @Test
  @DisplayName("Java 1: i = 2; (i = 3) * i")
  void java1() {
    assertEquals(___, EvaluationOrder.assignInLeft());
  }

  @Test
  @DisplayName("Java 2: a = 9; a += (a = 3)")
  void java2() {
    assertEquals(___, EvaluationOrder.compoundSavesLeft());
  }

  @Test
  @DisplayName("Java 3: 왼쪽이 예외로 끝나면")
  void java3() {
    var t = new Trace();
    assertEquals(___, EvaluationOrder.leftAbrupt(t));
    assertEquals(List.of(___), t.events());
  }

  @Test
  @DisplayName("Java 4: 1 / (0 * loseBig())")
  void java4() {
    var t = new Trace();
    Exception e = assertThrows(Exception.class, () -> EvaluationOrder.divideWaits(t));
    assertEquals(___, e.getClass().getSimpleName());
  }

  @Test
  @DisplayName("Java 5: a + b * c")
  void java5() {
    var t = new Trace();
    EvaluationOrder.precedence(t);
    assertEquals(List.of(___), t.events());
  }

  @Test
  @DisplayName("Java 6: concat3(s, s, s = \"gone\")")
  void java6() {
    assertEquals(___, EvaluationOrder.arguments());
  }

  @Test
  @DisplayName("Java 7: null.concat(arg())")
  void java7() {
    var t = new Trace();
    assertThrows(NullPointerException.class, () -> EvaluationOrder.nullReceiver(t));
    assertEquals(List.of(___), t.events());
  }

  @Test
  @DisplayName("Java 8: null[index()] = rhs()")
  void java8() {
    var t = new Trace();
    assertThrows(NullPointerException.class, () -> EvaluationOrder.arrayAssign(t));
    assertEquals(List.of(___), t.events());
  }

  @Test
  @DisplayName("Java 9: null[index()] += rhs()")
  void java9() {
    var t = new Trace();
    assertThrows(NullPointerException.class, () -> EvaluationOrder.arrayCompound(t));
    assertEquals(List.of(___), t.events());
  }

  @Test
  @DisplayName("Java 10: new StringBuilder(arg()) 의 첫 명령")
  void java10() throws IOException {
    assertEquals(___, opcodesOf(EvaluationOrder.class, "newThenArgs").getFirst());
  }
}
```

## 2. 따라 치기: CPython
파일: `labs/cpython/q03/evaluation_order.py`
```python
"""Q03 평가 순서 (PyRef §6.16). 함수 하나 = 가설 하나. t 는 support.trace.Trace."""


def binary(t):
    """Python 1"""
    return t.log("a", 1) + t.log("b", 2) * t.log("c", 3)


def assign_subscript(t):
    """Python 2"""
    d = {}
    t.log("obj", d)[t.log("key", "k")] = t.log("value", 1)
    return d


def assign_none_subscript(t):
    """Python 3 (Java 8과 비교)"""
    t.log("obj", None)[t.log("key", 0)] = t.log("value", 1)


def augmented_none_subscript(t):
    """Python 4 (Java 9와 비교)"""
    t.log("obj", None)[t.log("key", 0)] += t.log("value", 1)


def augmented_walrus():
    """Python 5 (Java 2와 비교)"""
    x = 9
    x += (x := 3)
    return x


def call(t):
    """Python 6"""
    return t.log("func", max)(t.log("a", 1), t.log("b", 2))


def chained(t, a, b, c):
    """Python 7"""
    return t.log("a", a) < t.log("b", b) < t.log("c", c)


def dict_comprehension(t):
    """Python 8"""
    return {t.log("key", k): t.log("value", k) for k in [1]}
```

파일: `labs/cpython/tests/test_q03_evaluation_order.py`
```python
"""Q03. 빈칸 자리에 내 예측을 쓴다. 비교 실패 전 실행 오류를 확인한다."""

import pytest

from q03 import evaluation_order as eo
from support.trace import Trace


def test_q03_python_1_binary():
    t = Trace()
    eo.binary(t)
    assert t.events == [___]  # Python 1


def test_q03_python_2_assign_subscript():
    t = Trace()
    eo.assign_subscript(t)
    assert t.events == [___]  # Python 2


def test_q03_python_3_assign_none():
    t = Trace()
    with pytest.raises(TypeError):
        eo.assign_none_subscript(t)
    assert t.events == [___]  # Python 3


def test_q03_python_4_augmented_none():
    t = Trace()
    with pytest.raises(TypeError):
        eo.augmented_none_subscript(t)
    assert t.events == [___]  # Python 4


def test_q03_python_5_augmented_walrus():
    assert eo.augmented_walrus() == ___  # Python 5


def test_q03_python_6_call():
    t = Trace()
    eo.call(t)
    assert t.events == [___]  # Python 6


def test_q03_python_7_chained():
    t = Trace()
    assert eo.chained(t, 1, 2, 3) is True
    assert t.events == [___]  # Python 7 참일 때
    t = Trace()
    assert eo.chained(t, 3, 2, 1) is False
    assert t.events == [___]  # Python 7 첫 비교가 거짓일 때


def test_q03_python_8_dict_comprehension():
    t = Trace()
    eo.dict_comprehension(t)
    assert t.events == [___]  # Python 8
```

## 3. 따라 치기: C → LLVM IR
파일: `labs/llvm/q03/evaluation_order.c`
```c
/* Q03 평가 순서 (C N3220 §6.5). f, g 의 본문은 order_main.c 에 있다. */
int f(void);
int g(void);

int plus(void) { return f() + g(); }          /* C 2, C 4 */
int both(void) { return f() && g(); }         /* C 3 */
int twice(int i) { i = i++ + 1; return i; }   /* C 1 */
```

파일: `labs/llvm/q03/order_main.c`
```c
#include <stdio.h>

int plus(void);

int f(void) { putchar('f'); return 1; }
int g(void) { putchar('g'); return 2; }

int main(void) {
  plus();
  putchar('\n');
  return 0;
}
```

파일: `labs/llvm/tests/test_q03_evaluation_order_ir.py`
```python
"""Q03. ir / clang_warnings / run_c 는 conftest.py 의 도구다. 빈칸에 내 예측."""


def body(ir_text, name):
    """IR 에서 함수 하나의 본문만 잘라 낸다."""
    start = ir_text.index(f"@{name}(")
    return ir_text[start:ir_text.index("\n}\n", start)]


def test_q03_c_1_unsequenced_warning(clang_warnings):
    assert ("unsequenced" in clang_warnings("q03/evaluation_order.c")) == ___  # C 1


def test_q03_c_2_call_order_in_ir(ir):
    plus = body(ir("q03/evaluation_order.c", "-O0"), "plus")
    assert (plus.index("@f(") < plus.index("@g(")) == ___  # C 2


def test_q03_c_3_and_branches(ir):
    both = body(ir("q03/evaluation_order.c", "-O0"), "both")
    assert ("br i1" in both) == ___  # C 3


def test_q03_c_4_runtime_order(run_c):
    out = run_c(["q03/order_main.c", "q03/evaluation_order.c"], "-O2")
    assert out == ___  # C 4 (줄바꿈까지)
```

## 4. 돌리고 판정하기
```bash
make q Q=03
make javap C=journey.q03.EvaluationOrder      # Java 1: iconst_3 다음에 무엇이? Java 9: dup2 는 왜?
make dis   F=labs/cpython/q03/evaluation_order.py   # Python 2: STORE_SUBSCR 앞에 무엇이 어떤 순서로?
make ir    F=labs/llvm/q03/evaluation_order.c
```
- **초록**: 해당 실행 조건에서 예측이 살아남았습니다. 언어 표준의 보장인지, 특정 구현 출력인지 원문으로 구분합니다. C 2·C 4처럼 표준이 보장하지 않는 결과는 관찰값이 맞더라도 △일 수 있습니다.
- **값 비교 실패**: 먼저 컴파일·테스트 수집이 정상인지 확인하고 실행 오류·오타·환경 문제를 배제합니다. 정상 실행된 비교의 expected(내 예측)와 actual(실제)을 가설 노트로 옮기고 ✗ 표시합니다. **고치기 전에** "어긋난 곳"과 "고친 모델"을 쓰고, 테스트 값은 흔적을 남기며 고칩니다.
- Java와 Python, C를 나란히 놓습니다: **Java 8 · Python 3**, **Java 9 · Python 4**, **Java 2 · Python 5**, **Java 5 · Python 1 · C 2**. 어디서 같고 어디서 갈렸나?

## 5. 비틀어 보기
- Java 2를 `a = a + (a = 3)`로 바꾸면? Python `x = x + (x := 3)`은?
- Java 7을 static 메서드 호출로 바꾸면 null 수신 식은 평가될까? (JLS Example 15.12.4.1-1)
- Java 10의 `new`와 `invokespecial` 사이에 무엇이 있나? 배열 `new int[dim()][dim()]`은 할당이 크기 식보다 먼저일까 나중일까? (§15.10.2)
- Python 8의 `dis` 출력을 예측과 대조한 뒤, Python 3.8 이전 dict **comprehension**의 키와 값 평가 규칙이 바뀐 이유를 §6.2.7 변경 메모에서 확인합니다.
- C 2를 `-O2`로 보면 순서가 남아 있나? `gcc`가 있다면 같은 순서일까? 표준이 정하지 않은 것을 테스트로 고정하면 무엇이 문제일까?
- C 1: `-fsanitize=undefined`로 `twice(1)`을 실행하면?

## 질문을 더 만드는 법
기존 H의 식에서 조건 하나만 바꾸고, 어떤 이벤트까지 관찰 가능한지 먼저 정합니다. 표준이 순서를 보장하지 않는 C 결과 하나를 여러 컴파일러에서 얻더라도 그 관찰을 보편 규칙으로 일반화하지 않습니다.

- Java 8·Java 9에서 배열을 null이 아닌 값으로 바꾸고 인덱스를 범위 밖으로 하면 예외가 나기 전까지 index와 RHS 중 무엇이 기록될까? 단순 대입과 복합 대입을 각각 예측하고 JLS §15.26.1·§15.26.2와 대조하세요.
- Python 8에서 같은 key를 두 번 만드는 dictionary comprehension으로 바꾸면 각 반복에서 key와 value 중 무엇이 먼저 평가되고, 어떤 결과가 남을까? Python 3.14 언어 참조 §6.2.7을 읽고 `Trace` 이벤트와 최종 dictionary를 분리해 관찰하세요.
- C 3의 `&&`를 bitwise `&`로 바꾸면 IR의 분기와 `g()` 호출에 대해 무엇을 예측할까? C23 draft N3220 §6.5.14와 §6.5.11을 비교하고 `-O0`·`-O2` 출력은 구현 관찰로만 기록하세요.
- Java·Python의 추적 함수와 C의 `putchar`는 관찰을 위해 추가한 부수 효과입니다. 표식을 제거하거나 순수한 식으로 바꾸면 최적화된 IR·바이트코드에서 무엇이 달라지고, 그 차이가 언어의 평가 규칙을 바꾼 증거인지 따져 보세요.

## 완료 조건
- [ ] `make q Q=03` 통과, 빈칸 없음
- [ ] 개인 비공개 보관함의 `Q03 가설`에 verdict를 판정하고, 틀린 H마다 "고친 모델"을 기록
- [ ] 틀린 예측에서 출발한 개인 코넬 노트 (예: `jls-15.26`, `pyref-7.2`, `c-6.5`)
- [ ] 개인 보관함에 "세 언어가 다르게 답한 이유"를 다루는 zettel 1개
- [ ] 지도 체크: 읽은 절

## 회고
