---
type: map
spec: LangRef
tags: [map, llvm]
---
# LLVM (와 C) 지도

> [[00-START-HERE|Home]] · LLVM Language Reference: https://llvm.org/docs/LangRef.html · 패스 목록: https://llvm.org/docs/Passes.html · C 표준 작업 초안 N3220(C23): https://www.open-std.org/jtc1/sc22/wg14/www/docs/n3220.pdf
> 실습 `labs/llvm` · 도구 [[tool-llvm]], [[tool-cmake]]

C 소스를 `clang`으로 LLVM IR로 바꿔 **읽는** 것이 출발점입니다. C 표준은 "무엇이 정의되어 있나"를, IR은 "컴파일러가 그것을 어떻게 이해했나"를 보여 줍니다.

## 1. 모듈과 함수
- [ ] Module Structure, Functions, Linkage Types
- [ ] Parameter Attributes, Function Attributes

## 2. 타입과 값
- [ ] Type System (정수 `iN`, 포인터 `ptr`, 벡터)
- [ ] Poison Values, Undefined Values: C의 UB가 IR에서 어떻게 표현되나

## 3. 명령어
- [ ] Binary Operations (`add`와 `nsw`/`nuw` 플래그)
- [ ] Memory Access (`alloca`, `load`, `store`, `getelementptr`)
- [ ] Terminator Instructions (`br`, `switch`, `ret`)
- [ ] `call`과 `tail`/`musttail`, `invoke`/`landingpad`(예외)

## 4. 최적화
- [ ] `-O0`과 `-O2` IR 비교
- [ ] `opt -passes=mem2reg`, `instcombine`, SSA와 `phi`

## 5. C 표준 (N3220)
- [ ] §6.5 Expressions: 평가 순서, unsequenced, 부작용
- [ ] §6.2.5 / §6.3 정수 타입과 변환, 부호 있는 정수 넘침은 UB

## 관련 퀘스트
- [[Q02-same-addition-three-execution-paths|Q02 같은 덧셈, 세 실행 경로]] · [[Q03-evaluation-order|Q03 평가 순서]] · [[Q04-integer-overflow|Q04 정수가 넘치면]] · [[Q06-cost-of-one-function-call|Q06 함수 호출 한 번의 비용]] · [[Q08-build-c-with-cmake|Q08 CMake로 C 빌드하기]] · [[Q11-how-exceptions-are-implemented|Q11 예외는 어떻게 구현되나]]
