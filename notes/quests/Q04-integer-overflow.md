---
type: quest
id: Q04
status: planned
runtimes: [jvm, cpython, llvm]
---
# Q04 정수가 넘치면

> [[00-START-HERE|Home]] · 전체 카드와 경계 사례 비교는 계획 단계입니다. 아래 첫 실험은 정수 표현의 차이 일부만 다룹니다.

## 질문
각 언어의 정수 경계에서 덧셈을 하면 어떤 의미가 적용되고, 구현은 그 의미를 어떻게 표현할까? C에서는 signed와 unsigned를 구별해 예측한다.

## 첫 따라 하기 — 표현 가능한 정수의 경계

### 실행 전에 생각하기
학습 기록에 Java `int`, Python `sys.maxsize`, C `unsigned int`가 각각 어떤 종류의 경계인지 적습니다. 아래 식을 실행하면 어떤 값이나 관찰이 나올지, 언어 규칙과 구현 관찰 중 무엇을 근거로 예측하는지도 먼저 씁니다.

| 경로 | 직접 예측할 식 | 내 예측과 근거 |
|---|---|---|
| Java | `Integer.MAX_VALUE + 1` | |
| Python | `sys.maxsize + 1` | |
| C | `UINT_MAX + 1u` | |

### 직접 입력하고 관찰하기
1. `jshell`을 열고 직접 입력합니다.

```java
int value = Integer.MAX_VALUE;
value + 1
```

2. Python REPL에서 같은 질문을 다른 정수 표현으로 확인합니다.

```python
import sys
value = sys.maxsize
value + 1
```

3. 먼저 `mkdir -p labs/llvm/q04`를 실행합니다. `labs/llvm/q04/overflow.c`를 직접 만들고 다음 C 코드를 입력합니다.

```c
#include <limits.h>
#include <stdio.h>

int main(void) {
    unsigned int value = UINT_MAX;
    printf("%u\n", value + 1u);
    return 0;
}
```

저장소 루트에서 컴파일·실행합니다. 기준 LLVM의 실행 파일 경로는 `Makefile`의 `LLVM_BIN`에서, 버전은 `make doctor`에서 확인합니다. 아래는 저장소의 기본 Homebrew 경로 예시이며, 다른 경로라면 그 `clang`으로 바꿉니다. 실행 파일은 이 카드에서 만든 경로에만 둡니다.

```bash
/opt/homebrew/opt/llvm/bin/clang -std=c23 -fsanitize=undefined -fno-sanitize-recover=all \
  labs/llvm/q04/overflow.c -o labs/llvm/q04/overflow-run
labs/llvm/q04/overflow-run
```

관찰한 값과 명세가 보장하는 범위를 따로 기록합니다. 다음에는 별도 복사본에서 `unsigned int`를 `int`, `UINT_MAX`를 `INT_MAX`, `value + 1u`를 `value + 1`, `printf` 형식 `%u`를 `%d`로 함께 바꿔 sanitizer 관찰을 비교합니다. 형식 지정자도 맞춰야 별도의 variadic argument type mismatch가 섞이지 않습니다. signed overflow 실행 결과를 C의 보장된 값으로 해석하지 말고, N3220 §6.5와 Clang 도구의 진단을 구분합니다. 파일·실행 파일은 본인이 만든 것만 정리합니다.

### 기록하고 비틀기
- 세 경로에서 타입의 범위, 산술 결과의 규칙, 도구가 보여 준 사실을 서로 다른 칸에 적습니다.
- C의 compiler option을 하나 바꾸면 어떤 규칙이 바뀌고, 무엇은 바뀌지 않는지 예측한 뒤 한 번에 하나만 바꿉니다.
- 이 실험은 경계 덧셈의 작은 표본입니다. 모든 정수 연산이나 LLVM IR의 poison 전파를 설명하지 않습니다.

## 후속 질문 후보 (계획)
- Java `int`와 `long`의 범위 끝에서 같은 덧셈을 하면 무엇을 예측할까? [JLS §4.2.2](https://docs.oracle.com/javase/specs/jls/se25/html/jls-4.html#jls-4.2.2)에서 범위와 연산 규칙을 구분한다.
- Python 정수의 크기를 늘렸을 때 값과 `sys.getsizeof()` 관찰은 각각 무엇을 말해 줄까? [Python 데이터 모델 §3.2](https://docs.python.org/3.14/reference/datamodel.html#the-standard-type-hierarchy)과 구현별 메모리 크기를 구분한다.
- C의 signed 연산과 unsigned 연산에서 경계 밖 결과의 규칙은 같은가? [N3220](https://www.open-std.org/jtc1/sc22/wg14/www/docs/n3220.pdf) §6.2.5·§6.5와 [LLVM `add`](https://llvm.org/docs/LangRef.html#add-instruction)를 비교한다. 정의되지 않은 동작의 출력은 정답으로 취급하지 않는다.

## 심화 읽을 곳과 도구 (계획)
JLS §4.2.2, §15.18.2 · CPython `Objects/longobject.c` · C N3220 §6.5 · LangRef poison, `nsw` · `clang -fsanitize=undefined`, `opt -passes=instcombine`
