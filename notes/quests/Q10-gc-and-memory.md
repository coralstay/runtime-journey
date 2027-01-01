---
type: quest
id: Q10
status: planned
runtimes: [jvm, cpython, llvm]
---
# Q10 GC와 메모리 관찰

> [[00-START-HERE|Home]] · 전체 카드는 계획 단계입니다. 아래 첫 실험은 CPython 순환 참조와 weak reference를 관찰하며 수거 시점을 보장하지 않습니다.

## 질문
쓰레기는 누가 치우나? JVM GC, CPython 참조 카운트와 순환 GC, C의 수동 관리를 도구로 관찰한다.

## 첫 따라 하기 — 순환 참조와 관찰자의 약한 참조

### 실행 전에 생각하기
서로 참조하는 두 객체에서 외부 변수 이름을 지운 뒤, weak reference가 언제 살아 있는지 예측합니다. 자동 수거와 명시적인 `gc.collect()`가 각각 무엇을 보장한다고 생각하는지 따로 기록합니다.

### 직접 입력하고 관찰하기
Python REPL에서 다음 코드를 직접 입력합니다. 각 `print`와 수거 호출의 의미를 실행 전에 한 줄씩 적습니다.

```python
import gc
import weakref

class Node:
    pass

left = Node()
right = Node()
left.peer = right
right.peer = left
observed = weakref.ref(left)
del left, right
print(observed() is None)
collected = gc.collect()
print(collected)
print(observed() is None)
```

실제 Python 구현·버전, 명시적 수거 전후의 관찰, `gc.collect()`가 돌려 준 수를 기록합니다. 자동 수거 타이밍은 실행 시점에 따라 달라질 수 있고 `weakref`는 강한 참조가 아닙니다. CPython 참조 횟수만으로 순환 객체의 수명을 설명할 수 있는지 [Python `gc`](https://docs.python.org/3.14/library/gc.html)를 읽어 검토합니다.

### 기록하고 비틀기
- 노드 하나만 남기거나 순환을 끊으면 예측이 어떻게 바뀌는지 하나씩 바꿔 봅니다.
- `gc.collect()` 전의 관찰을 다른 구현·실행과 일반화하지 않습니다.
- JVM 수거 시점, C의 객체 수명·allocator, RSS와 heap 사용량은 별도의 실험으로 남깁니다. 이 실험에서 `System.gc()`나 프로세스 메모리 수치를 수거 보장으로 해석하지 않습니다.
- JVM heap·JFR·NMT를 직접 비교하려면 [[Q16-jvm-memory-diagnostics|Q16 JVM 메모리 진단과 JFR]]을, C++ 객체 수명·RAII·sanitizer를 보려면 [[Q18-cpp-memory-and-sanitizers|Q18 C++ 메모리와 sanitizer]]를 이어서 진행합니다. 두 카드는 서로 다른 런타임·언어 모델입니다.

## 후속 질문 후보 (계획)
- Java 객체에 닿는 참조를 없애면 수거 시점과 힙 통계는 어떻게 변할까? [JVMS §2.5.3](https://docs.oracle.com/javase/specs/jvms/se25/html/jvms-2.html#jvms-2.5.3)의 규격과 특정 GC의 관찰을 구분한다.
- CPython에서 서로 참조하는 객체와 그렇지 않은 객체의 수명은 어떻게 관찰할까? [Python `gc` 문서](https://docs.python.org/3.14/library/gc.html)와 참조 카운트 관찰의 영향을 확인한다.
- C의 자동 저장 기간 변수와 동적 할당 객체는 수명이 어떻게 다를까? [N3220](https://www.open-std.org/jtc1/sc22/wg14/www/docs/n3220.pdf) §6.2.4·§7.24.3과 도구 출력을 구분한다.

## 심화 읽을 곳과 도구 (계획)
`jcmd GC.heap_info`, `jstat -gcutil`, JFR · `sys.getrefcount`, `gc` · LangRef `alloca`
