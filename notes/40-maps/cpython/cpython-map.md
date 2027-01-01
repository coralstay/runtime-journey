---
type: map
spec: CPython
tags: [map, cpython]
---
# CPython 3.14 구현 지도

> [[00-START-HERE|Home]] · 소스: https://github.com/python/cpython/tree/3.14 · 개발자 안내: https://devguide.python.org/ · 실습 `labs/cpython` · 도구 [[tool-cpython]]

언어 참조([[pyref-map|PyRef-map]])가 "무엇을 해야 하나"라면, 이 지도는 "CPython이 그것을 어떻게 하나"입니다.

## 1. 컴파일 파이프라인
- [ ] 토큰과 AST: `tokenize`, `ast` 모듈, `Parser/`
- [ ] 바이트코드 컴파일: `Python/compile.c`, `Python/flowgraph.c`, `Python/codegen.c`
- [ ] 코드 객체: `co_code`, `co_consts`, `co_exceptiontable`

## 2. 실행기
- [ ] 평가 루프: `Python/ceval.c`, 명령 정의 `Python/bytecodes.c`
- [ ] 특수화 적응형 인터프리터(PEP 659): `Python/specialize.c`, `dis.dis(f, adaptive=True)`
- [ ] tail-call 인터프리터(3.14, clang 필요): LLVM 쪽 `musttail`과 만나는 곳
- [ ] 실험적 JIT: `Tools/jit/`, 빌드할 때 LLVM을 씁니다.

## 3. 객체와 메모리
- [ ] `PyObject`와 참조 카운트: `Include/object.h`, `sys.getrefcount`
- [ ] `int`의 내부 표현: `Objects/longobject.c`
- [ ] 순환 GC: `Python/gc.c`, `gc` 모듈

## 4. import와 실행 시작
- [ ] `importlib._bootstrap`, `sys.path`, `-X importtime`

## 5. 동시성
- [ ] GIL 없는 빌드(PEP 703, PEP 779)
- [ ] 다중 인터프리터(PEP 734)

## 관련 퀘스트
- [[Q02-same-addition-three-execution-paths|Q02 같은 덧셈, 세 실행 경로]] · [[Q03-evaluation-order|Q03 평가 순서]] · [[Q04-integer-overflow|Q04 정수가 넘치면]] · [[Q06-cost-of-one-function-call|Q06 함수 호출 한 번의 비용]] · [[Q09-observing-jit|Q09 JIT 관찰]] · [[Q10-gc-and-memory|Q10 GC와 메모리 관찰]]
