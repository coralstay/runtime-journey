---
type: quest
id: Q07
status: planned
runtimes: [jvm, cpython, llvm]
---
# Q07 클래스 로딩과 import

> [[Home]] · 로드맵 단계입니다. 시작할 때 Claude에게 "Q07 퀘스트 카드 만들어줘"라고 요청하면 따라 칠 코드와 예측 빈칸이 있는 카드로 만들어 줍니다.

## 질문
코드가 처음 쓰일 때 무엇이 일어나나? JVM의 로딩, 링킹, 초기화와 Python의 import, C의 정적·동적 링크를 비교한다.

## 읽을 곳과 도구 (예정)
JLS 12장, JVMS 5장 · PyRef 5장 · `-Xlog:class+load`, `-X importtime`, `otool -L`
