---
type: quest
id: Q10
status: planned
runtimes: [jvm, cpython, llvm]
---
# Q10 GC와 메모리 관찰

> [[Home]] · 로드맵 단계입니다. 시작할 때 Claude에게 "Q10 퀘스트 카드 만들어줘"라고 요청하면 따라 칠 코드와 예측 빈칸이 있는 카드로 만들어 줍니다.

## 질문
쓰레기는 누가 치우나? JVM GC, CPython 참조 카운트와 순환 GC, C의 수동 관리를 도구로 관찰한다.

## 읽을 곳과 도구 (예정)
`jcmd GC.heap_info`, `jstat -gcutil`, JFR · `sys.getrefcount`, `gc` · LangRef `alloca`
