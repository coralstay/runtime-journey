---
type: quest
id: Q09
status: planned
runtimes: [jvm, cpython, llvm]
---
# Q09 JIT 관찰

> [[Home]] · 로드맵 단계입니다. 시작할 때 Claude에게 "Q09 퀘스트 카드 만들어줘"라고 요청하면 따라 칠 코드와 예측 빈칸이 있는 카드로 만들어 줍니다.

## 질문
자주 실행되는 코드는 어떻게 빨라지나? HotSpot C1/C2, CPython 특수화와 실험적 JIT, LLVM 최적화 패스를 비교한다.

## 읽을 곳과 도구 (예정)
`-XX:+PrintCompilation`, `-XX:+PrintInlining` · `dis(adaptive=True)` · `opt -O2`, `lli`
