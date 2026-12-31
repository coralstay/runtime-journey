---
type: map
tags: [map, home]
---
# Runtime Journey

같은 질문을 **JVM · CPython · LLVM** 세 런타임에서 스펙과 실험으로 확인하는 여행입니다.
기준 판: Java SE 25 (JLS, JVMS) · Python 3.14 (언어 참조, CPython) · LLVM 23 (Homebrew) · C23 작업 초안 N3220

## 한 퀘스트를 도는 법
1. **카드 읽기**: 아래 퀘스트를 열고 "왜", "읽을 곳", "질문"을 봅니다.
2. **원문 읽기**: 지도에서 절을 찾아 읽습니다. 떠오른 것은 `00-inbox`에 적습니다.
3. **직접 타이핑**: `labs/`의 껍데기에서 건너뛰기 표시(`@Disabled`, `pytestmark`)를 지우고 코드와 테스트를 씁니다.
4. **막히면 IDE AI에게 묻기**: "힌트 1단계", "이 절 어디를 읽어야 해?", "내 테스트 리뷰해 줘"처럼 묻습니다. AI는 정답 대신 질문과 근거로 답합니다(`AGENTS.md`).
5. **노트**: 코넬 노트(`10-cornell`)와 zettel(`20-zettel`)을 씁니다. 다른 런타임의 노트와 잇습니다.
6. **확인**: `make q Q=03`, 그리고 커밋 전에 `make check`를 돌립니다.

## 퀘스트
| | 퀘스트 | 런타임 |
|---|---|---|
| 0 | [[Q00 준비와 IDE]] | 도구 |
| 1 | [[Q01 빌드 도구 Make Gradle uv]] | 빌드 |
| 2 | [[Q02 같은 덧셈, 세 런타임]] | JVM · CPython · LLVM |
| 3 | [[Q03 평가 순서]] | JVM · CPython · LLVM |
| 4 | [[Q04 정수가 넘치면]] | JVM · CPython · LLVM |
| 5 | [[Q05 Gradle 깊게]] | 빌드 |
| 6 | [[Q06 함수 호출 한 번의 비용]] | JVM · CPython · LLVM |
| 7 | [[Q07 클래스 로딩과 import]] | JVM · CPython · LLVM |
| 8 | [[Q08 CMake로 C 빌드하기]] | 빌드 · LLVM |
| 9 | [[Q09 JIT 관찰]] | JVM · CPython · LLVM |
| 10 | [[Q10 GC와 메모리 관찰]] | JVM · CPython · LLVM |
| 11 | [[Q11 예외는 어떻게 구현되나]] | JVM · CPython · LLVM |
| 12 | [[Q12 동시성과 메모리 모델]] | JVM · CPython · LLVM |
| 13 | [[Q13 패키징과 배포]] | JVM · CPython · 빌드 |

## 지도 (스펙 목차)
- 언어 규칙: [[JLS-map]] (19장) · [[PyRef-map]] (10장)
- 실행 규칙과 구현: [[JVMS-map]] (7장) · [[cpython-map]] · [[llvm-map]] (C 표준 포함)

## 도구 치트시트
- 빌드: [[tool-make]] · [[tool-gradle]] · [[tool-uv]] · [[tool-cmake]]
- 런타임: [[tool-jvm]] · [[tool-cpython]] · [[tool-llvm]]
