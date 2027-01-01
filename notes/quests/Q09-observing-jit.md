---
type: quest
id: Q09
status: planned
runtimes: [jvm, cpython, llvm]
---
# Q09 JIT 관찰

> [[00-START-HERE|Home]] · 전체 카드는 계획 단계입니다. 아래 첫 실험은 CPython bytecode 관찰이며, JIT나 실행 속도 측정 실험은 아닙니다.

## 질문
자주 실행되는 코드는 어떻게 빨라지나? HotSpot의 C1/C2 JIT 컴파일 계층, CPython 특수화와 실험적 JIT, LLVM 최적화 패스를 비교한다.

## 첫 따라 하기 — CPython bytecode의 적응적 관찰

### 실행 전에 생각하기
함수 정의 직후와 반복 호출 뒤의 기본 bytecode가 같을지, `adaptive=True` 관찰이 무엇을 추가로 보여 줄지 각각 예측합니다. bytecode 변화와 JIT 컴파일은 같은 주장인지도 적습니다.

### 직접 입력하고 관찰하기
저장소 루트에서 Python REPL을 열고 다음을 직접 입력합니다. 먼저 반복 호출 전의 출력을 기록하고, 그다음 반복 호출 후 다시 관찰합니다.

```python
import dis

def add(left, right):
    return left + right

dis.dis(add, adaptive=True)
for _ in range(10_000):
    add(1, 2)
dis.dis(add, adaptive=True)
```

실제 CPython 버전과 호출 횟수를 함께 적습니다. 두 출력이 다르거나 같다는 사실만으로 실행 기계어가 만들어졌다고 결론 내리지 않습니다. `dis`가 관찰하는 범위는 [Python `dis`](https://docs.python.org/3.14/library/dis.html)와 대조합니다.

### 기록하고 비틀기
- 같은 함수를 다른 인자 타입으로 호출할 때 특수화 관찰이 어떻게 달라질지 예측해 한 조건씩 바꿉니다.
- 별도 실험에서 HotSpot 컴파일 로그와 `opt -O2` 산출물을 비교하되, JVM의 실행 중 컴파일과 LLVM의 오프라인 최적화를 구분합니다.
- 안정적인 JIT 임계값·속도 비교·모든 CPython 빌드의 동작은 이 첫 실험에서 다루지 않습니다.

## 후속 질문 후보 (계획)
- 호출 횟수를 늘릴 때 HotSpot 컴파일 로그와 실행 시간은 어떻게 달라질까? 워밍업과 측정 구간을 분리하고 [Java 도구 문서](https://docs.oracle.com/en/java/javase/25/docs/specs/man/java.html)에서 옵션을 확인한다.
- CPython의 bytecode 특수화와 JIT 컴파일은 같은 것일까? [Python `dis`](https://docs.python.org/3.14/library/dis.html)와 [CPython JIT 구현 문서](https://github.com/python/cpython/blob/3.14/InternalDocs/jit.md)를 구분해 읽는다.
- 같은 LLVM IR에 최적화 패스를 적용한 결과는 실행 중 컴파일의 증거일까? [LLVM `opt` 안내](https://llvm.org/docs/CommandGuide/opt.html)에서 도구의 입력·출력을 확인한다.

JFR로 HotSpot compilation event를 더 살펴보거나, allocation·GC 사건과 heap 지표를 분리해 관찰하려면 [[Q16-jvm-memory-diagnostics|Q16 JVM 메모리 진단과 JFR]]을 이어서 진행한다. JFR event 하나만으로 성능 원인을 확정하지 않는다.

## 심화 읽을 곳과 도구 (계획)
`-XX:+PrintCompilation`, `-XX:+PrintInlining` · `dis(adaptive=True)` · `opt -O2`, `lli`
