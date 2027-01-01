---
type: map
tags: [map, home]
---
# Runtime Journey

Java를 JVM에서, Python을 CPython에서 실행하는 과정과 Clang/LLVM의 C 컴파일 경로를 살펴보고, PostgreSQL·Valkey 서버의 실행·메모리 모델을 실험합니다. LLVM은 언어 런타임이 아니라 컴파일러 도구 모음이고 LLVM IR은 컴파일 중간 표현입니다.
기준 판: Java SE 25 (JLS, JVMS) · Python 3.14 (언어 참조, CPython) · LLVM 23 (Homebrew) · C23 작업 초안 N3220 · PostgreSQL 19 · Valkey 8

카드 번호·코드 경로·테스트 문법이 낯설면 [[reading-first-experiment-cards|처음 실험 카드의 표기와 코드 읽기]]를 먼저 봅니다.
`H`는 hypothesis(가설)의 약자로, `H1`은 가설을 세워 볼 첫 번째 항목이라는 뜻입니다. 물음에 대한 **내 예측과 근거**를 기록하고 실험으로 확인합니다. Q03은 `Java 1`, `Python 1`, `C 1`, Q14·Q15는 `PostgreSQL 1`, `Valkey 1`처럼 이름을 직접 표시합니다. Q09의 HotSpot `C1`·`C2`는 별도의 컴파일러 계층 이름입니다.
코드 편집기는 IntelliJ를 기본으로 씁니다. IdeaVim을 사용할 때는 [[tool-ideavim]]을 오른쪽 편집기 분할에 열어 탭을 고정하고, 왼쪽에서 실험 코드를 편집합니다. 처음 설정은 [[Q00-start-here|Q00 준비와 IDE]]에 있습니다.

## 왜 직접 입력하나
이미 머릿속에 실행 모델(mental model)이 있습니다. 따라 치는 목적은 **그 모델이 틀린 곳을 찾는 것**입니다.
실험 카드의 `labs/` 코드에서는 테스트 빈칸(`___`)에 내 예측을 넣습니다. 실행 오류·오타·환경 문제를 제외한 뒤 값 비교가 실패했다면 그 예측은 반증된 것이고, 통과했다면 이번 실험 범위에서만 살아남은 것입니다. Q14·Q15는 빈칸 테스트가 아니라 격리한 서버에서 SQL/CLI 동작을 관찰합니다.

## 진행 가능한 카드와 순서

기본 실험 경로는 Q00 → Q01 → Q02 → Q03입니다. Q04–Q13에는 이제 각 주제의 **첫 따라 하기** 구간이 있어 작은 관찰부터 시작할 수 있지만, frontmatter의 `planned`는 전체 교안이 아직 완성되지 않았다는 뜻입니다. 서버를 준비하는 선택 실험은 Q14·Q15입니다. 이 작은 실험들만으로 언어·컴파일러·DBMS 전체를 익힐 수는 없으며, 카드별 범위와 빠진 심화 주제를 구분합니다.

## 처음 시작하는 순서

처음이라면 아래 순서만 따라오세요. 모든 용어나 실행 경로를 한 번에 이해할 필요는 없습니다. 화면에서 막힌 지점과 실행 결과를 기록해 두면 다음 단계로 이어갈 수 있습니다.

1. **Q00 열기**: [[Q00-start-here|Q00 준비와 IDE]]를 엽니다. 이 카드는 편집기·도구 준비와 첫 예측→실행→판정 한 바퀴를 연습하는 안내입니다. Q 번호는 카드 번호이고, `H1`, `H2`는 그 카드에서 생각해 볼 항목입니다. 표기가 낯설면 [[reading-first-experiment-cards|처음 실험 카드의 표기와 코드 읽기]]를 옆에 둡니다. IntelliJ에서 `[[...]]` 링크가 열리지 않으면 Project 창에서 실제 파일 `notes/quests/Q00-start-here.md`를 찾아 여세요.
2. **작업 파일 위치 알기**: `notes/quests/`에는 읽을 카드, `labs/`에는 직접 입력할 실험 코드, `notes/10-hypothesis/`에는 내 예측과 판정 기록이 있습니다. 경로는 모두 저장소 루트(`runtime-journey/`)를 기준으로 읽습니다. 코드를 입력하라고 카드가 안내하기 전에는 `labs/`를 고치지 않습니다.
3. **가설 기록 만들기**: Obsidian을 쓴다면 파일 탐색기에서 `notes/10-hypothesis/`에 새 노트를 만들고 이름을 `Q00 가설`로 지정한 뒤, 명령 팔레트의 **Templates: Insert template**에서 `hypothesis.md`를 넣습니다. 템플릿을 못 찾으면 Obsidian 설정의 Templates 폴더가 `_templates`인지 Q00에서 확인하세요. 템플릿의 `quest` 칸은 Q00 카드로 연결하고, `내 모델`에는 지금 알고 있다고 생각하는 내용을 자기 말로 적습니다. Obsidian을 쓰지 않는다면 같은 위치에 Markdown 파일을 직접 만들고 `notes/_templates/hypothesis.md`의 빈 구조를 참고하세요. 모르면 모른다고 적어도 됩니다. 이 기록과 예측은 학습자가 직접 씁니다.
4. **H1 하나부터 시작**: 예측 표에 H1만 옮겨 `내 예측`과 `근거`를 씁니다. 아직 실행하지 않은 H2–H5는 미리 채우지 않습니다. 카드의 H1 명령을 실행하고 출력과 판정을 기록한 뒤에야 H2로 갑니다.
5. **질문마다 반복**: Q00에서 매번 현재 H 하나만 예측하고, 카드에 대응하는 명령을 저장소 루트의 IntelliJ 내장 터미널에서 실행하고, `실제`와 판정을 기록합니다. H1·H2 뒤에는 카드의 환경 준비 단계를 거친 다음 H3–H5를 진행합니다. `make setup`은 Python 환경을 맞추고 Gradle 작업을 하며 필요한 다운로드가 생길 수 있으므로 실행 전에 이를 확인하세요. 이미 준비됐는지 불확실하면 설치를 반복하기 전에 카드의 `make doctor` 안내를 확인합니다.
6. **오류와 예측 불일치 구분**: 컴파일·수집 오류, 오타, 잘못된 디렉터리, 도구 준비 문제는 예측이 틀렸다는 증거가 아닙니다. H5의 `make check`가 성공해도 실제 테스트 수가 0이면 예측을 시험한 테스트가 없을 수 있습니다. 종료 상태와 출력의 수집 수, `make blanks`를 따로 기록하세요. H2의 `make -n`도 재귀 Makefile 명령을 실행할 수 있으므로 카드의 주의를 먼저 읽습니다.
7. **틀린 부분에서 배우기**: 정상적으로 실행된 값이 예측과 다르면 곧바로 예측 칸을 고치지 않습니다. 먼저 내 예측과 실제, 예측을 만든 모델의 문장, 그 문장과 맞지 않는 카드의 원문 절을 찾습니다. 그 뒤 `어긋난 곳`과 `고친 모델`을 적고, 바뀐 모델로 변형 하나를 다시 예측합니다. IDE AI에는 예측·실제와 읽은 절을 알려 주고 “정답을 말하지 말고 다음 확인 질문을 해 줘”라고 요청할 수 있습니다.
8. **다음 카드로 이동하기**: Q00 다음은 Q01 → Q02 → Q03입니다. 각 카드에서 같은 과정을 반복하되, `labs/` 코드 입력과 실행 명령은 해당 카드 지시를 따릅니다. Q01 이후 `make q Q=01`처럼 실행하는 명령도 저장소 루트에서 입력합니다. 각 카드의 추가 질문은 한 번에 하나씩 선택하면 됩니다.
9. **질문과 복습 남기기**: 타이핑 중 떠오른 질문은 `notes/00-inbox/`에 짧게 남깁니다. 원문을 읽고 정리할 때는 `notes/20-cornell/`, 실험 뒤 살아남거나 고친 주장 하나는 `notes/30-zettel/`에 기록합니다. 처음부터 이 노트들을 모두 만들 필요는 없습니다.

Q04–Q13은 주제별 첫 실험부터 해 볼 수 있지만 전체 교안은 계획 단계입니다. Q14·Q15는 선택적인 PostgreSQL·Valkey 서버 실험이므로 카드의 격리·실행 절차를 그대로 따릅니다. 어떤 첫 실험도 해당 기술 전체를 한 번에 가르치는 것은 아닙니다. Q04–Q13의 남은 범위는 아래 [[#Q04–Q13 계획 카드가 아직 미완성인 이유|계획표]]에서 확인할 수 있습니다.

한 실험이 끝나면 가설 노트의 남은 질문을 확인하고, 카드의 비틀어 보기를 다음 실험으로 삼으세요. 저장소 전체 점검은 `make check`, 학습 기록 점검과 판정 집계는 `make notes`입니다. 이 명령은 개별 예측 실험을 대신하지 않습니다.

## Q04–Q13 계획 카드가 아직 미완성인 이유

이 카드들은 현재 `status: planned`입니다. 이제 각 문서에 짧은 첫 따라 하기 구간이 있어 예측을 세우고 직접 실행할 수 있지만, 아직 전체 주제를 가르치는 완성 교안은 아닙니다. 카드마다 모든 실행 경로의 코드, 심화 실험, 충분한 오류 진단, 완료 조건과 검증이 갖춰지지 않았습니다. 따라서 첫 실험을 마쳤더라도 나머지 범위를 배웠다고 처리하지 않습니다. 저장소에는 전체 카드 작성이 미뤄진 일정상 이유가 기록되어 있지 않으므로 추측하지 않습니다.

| 카드 | 계획된 학습 범위 | 교안으로 완성하려면 필요한 것 |
|---|---|---|
| Q04 정수 오버플로 | Java 고정 폭 정수, Python 임의 정밀도 정수, C의 signed·unsigned 정수 의미와 LLVM 표현 | 첫 경계 실험 제공; LLVM IR, poison, 추가 입력 조합과 전체 테스트·판정 절차가 남음 |
| Q05 Gradle 심화 | 태스크 그래프, 증분 빌드, 의존성 해결, 테스트 필터를 Make와 비교 | 현재 그래프 dry-run 제공; 입력·출력 변경, 증분 빌드, 의존성·필터 실험이 남음 |
| Q06 함수 호출 비용 | JVM 프레임·호출 명령, CPython 호출, LLVM `call`·`tail`; 호출과 인자·반환·비용의 계층 차이 | 세 경로의 호출 표현 관찰 제공; 프레임 분석과 통제된 성능 측정이 남음 |
| Q07 클래스 로딩과 import | JVM의 로딩·링킹·초기화, Python 모듈 import, C의 정적·동적 링크 | 초기화·반복 import·macOS 의존성 목록 관찰 제공; loader·링킹 심화가 남음 |
| Q08 CMake로 C 빌드 | CMake의 configure·generate·build, 대상·의존성, Make와의 차이 | 분리된 첫 CMake 프로젝트 제공; 헤더 변경·generator·CLion·compile database 실험이 남음 |
| Q09 JIT 관찰 | HotSpot 컴파일 계층, CPython 특수화·실험적 JIT, LLVM의 오프라인 최적화 구분 | CPython adaptive bytecode 관찰 제공; HotSpot 로그·LLVM 대조·통제된 성능 실험이 남음 |
| Q10 GC와 메모리 | JVM 가비지 컬렉션, CPython 참조 횟수·순환 GC, C 객체 수명과 메모리 관리 | CPython 순환 참조 관찰 제공; JVM/C 실험과 heap·RSS의 안전한 비교가 남음 |
| Q11 예외 구현 | Java 예외 테이블, Python 예외 테이블, LLVM 예외 처리 표현과 호출 비용 | Java class-file 관찰 제공; Python·LLVM 표현과 예외/비예외 경로 비용이 남음 |
| Q12 동시성과 메모리 모델 | Java Memory Model, free-threaded CPython, LLVM atomic ordering | Java `join()` 관계 실험 제공; race-free 조건 비교와 Python/C 모델 실험이 남음 |
| Q13 패키징과 배포 | Java JAR·`jlink`, Python wheel, C 실행 파일과 플랫폼 의존성 | 현재 JAR 목록 확인 제공; Python/C 산출물과 대상 환경에서의 배포 검증이 남음 |

위 표에서 “첫 실험 제공”은 문서에 따라 할 작은 실험이 있다는 뜻이지 전체 카드의 완성이나 모든 도구 동작의 검증을 뜻하지 않습니다. 코드가 있는 구간은 학습자가 직접 입력하고 결과를 예측한 뒤 실행합니다. 기존 실험 경로 밖의 C++ 메모리 모델 및 ASan·UBSan·TSan 심화는 현재 Q04–Q13의 계획에 포함되어 있지 않으며 별도 범위로 남아 있습니다.

## 학습 기록 종류
| 폴더 | 무엇 | 언제 |
|---|---|---|
| `00-inbox` | 떠오른 질문 한 줄 | 타이핑하는 중 언제든 |
| `10-hypothesis` | 내 모델 → 예측 → 판정 → 고친 모델 | 실험 카드마다 하나 (돌리기 전에 시작) |
| `20-cornell` | 원문 한 절: Cue(질문) · Notes · Summary | 예측이 틀렸거나, 맞았는데 이유를 모를 때 |
| `30-zettel` | 주장 하나 | 실험으로 살아남거나 고쳐진 뒤 |

## 실험 카드 목록
| 번호 | 실험 카드 | 실행 대상 | 상태 |
|---|---|---|---|
| 0 | [[Q00-start-here|Q00 준비와 IDE]] | 도구·환경 | 진행 가능 |
| 1 | [[Q01-build-tools-make-gradle-uv|Q01 빌드 도구 Make Gradle uv]] | Make · Gradle · uv | 진행 가능 |
| 2 | [[Q02-same-addition-three-execution-paths|Q02 같은 덧셈, 세 실행 경로]] | JVM · CPython · C/LLVM | 진행 가능 |
| 3 | [[Q03-evaluation-order|Q03 평가 순서]] | Java · Python · C | 진행 가능 |
| 4 | [[Q04-integer-overflow|Q04 정수가 넘치면]] | JVM · CPython · C/LLVM | 첫 실험 · 전체 계획 |
| 5 | [[Q05-gradle-in-depth|Q05 Gradle 깊게]] | Gradle | 첫 실험 · 전체 계획 |
| 6 | [[Q06-cost-of-one-function-call|Q06 함수 호출 한 번의 비용]] | JVM · CPython · C/LLVM | 첫 실험 · 전체 계획 |
| 7 | [[Q07-class-loading-and-import|Q07 클래스 로딩과 import]] | JVM · CPython · C/LLVM | 첫 실험 · 전체 계획 |
| 8 | [[Q08-build-c-with-cmake|Q08 CMake로 C 빌드하기]] | CMake · C/LLVM | 첫 실험 · 전체 계획 |
| 9 | [[Q09-observing-jit|Q09 JIT 관찰]] | JVM · CPython · C/LLVM | 첫 실험 · 전체 계획 |
| 10 | [[Q10-gc-and-memory|Q10 GC와 메모리 관찰]] | JVM · CPython · C/LLVM | 첫 실험 · 전체 계획 |
| 11 | [[Q11-how-exceptions-are-implemented|Q11 예외는 어떻게 구현되나]] | JVM · CPython · C/LLVM | 첫 실험 · 전체 계획 |
| 12 | [[Q12-concurrency-and-memory-model|Q12 동시성과 메모리 모델]] | JVM · CPython · C/LLVM | 첫 실험 · 전체 계획 |
| 13 | [[Q13-packaging-and-deployment|Q13 패키징과 배포]] | JVM · CPython · 빌드 도구 | 첫 실험 · 전체 계획 |
| 14 | [[Q14-postgresql-modeling-and-concurrency|Q14 PostgreSQL 모델링과 동시성]] | PostgreSQL · SQL | 선택 실험 |
| 15 | [[Q15-valkey-data-structures-and-memory|Q15 Valkey 자료구조와 메모리]] | Valkey · CLI | 선택 실험 |

## 지도 (스펙 목차)
- 언어 규칙: [[jls-map|JLS-map]] (19장) · [[pyref-map|PyRef-map]] (10장)
- 실행 규칙과 구현: [[jvms-map|JVMS-map]] (7장) · [[cpython-map]] · [[llvm-map]] (C 표준 포함)
- 데이터베이스 서버: [[postgresql-map|PostgreSQL-map]] (모델링·MVCC·락·메모리·운영) · [[valkey-map|Valkey-map]] (자료구조·명령 실행·메모리·영속성)

## 도구 치트시트
- 편집기: [[tool-ideavim]] (IntelliJ용, 선택) · [[tool-nvim]] (독립 Neovim 실행)
- 빌드: [[tool-make]] · [[tool-gradle]] · [[tool-uv]] · [[tool-cmake]]
- 실행·컴파일 도구: [[tool-jvm]] · [[tool-cpython]] · [[tool-llvm]]
