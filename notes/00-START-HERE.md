---
type: map
tags: [map, home]
---
# Runtime Journey

Runtime Journey는 교안과 실험 도구를 보관하는 기준 저장소입니다. Java를 JVM에서, Python을 CPython에서 실행하는 과정과 Clang/LLVM의 C 컴파일 경로, PostgreSQL·Valkey 서버의 실행·메모리 모델을 실험합니다. LLVM은 언어 런타임이 아니라 컴파일러 도구 모음이고 LLVM IR은 컴파일 중간 표현입니다.
기준 판: Java SE 25 (JLS, JVMS) · Python 3.14 (언어 참조, CPython) · LLVM 23 (Homebrew) · C23 작업 초안 N3220 · PostgreSQL 19 · Valkey 8

런타임을 공부하는 이유는 소스 코드와 실행 결과 사이의 계층을 추적해 오류 원인을 좁히고, 성능·메모리·동시성 관찰을 해석하며, 표준이 보장한 의미와 한 구현에서만 관찰한 동작을 구분하기 위해서입니다. 작은 실험은 전체 시스템을 설명하지 않지만, 내 모델이 어디까지 유효한지 확인하게 해 줍니다.

카드 번호·코드 경로·테스트 문법이 낯설면 [[reading-first-experiment-cards|처음 실험 카드의 표기와 코드 읽기]]를 먼저 봅니다.
`H`는 hypothesis(가설)의 약자로, `H1`은 가설을 세워 볼 첫 번째 항목이라는 뜻입니다. 물음에 대한 **내 예측과 근거**를 기록하고 실험으로 확인합니다. Q03은 `Java 1`, `Python 1`, `C 1`, Q14·Q15는 `PostgreSQL 1`, `Valkey 1`처럼 이름을 직접 표시합니다. Q09의 HotSpot `C1`·`C2`는 별도의 컴파일러 계층 이름입니다.
코드 편집기는 IntelliJ를 기본으로 씁니다. IdeaVim을 사용할 때는 [[tool-ideavim]]을 오른쪽 편집기 분할에 열어 탭을 고정하고, 왼쪽에서 실험 코드를 편집합니다. 처음 설정은 [[Q00-start-here|Q00 준비와 IDE]]에 있습니다.

## 왜 직접 입력하나
이미 머릿속에 실행 모델(mental model)이 있습니다. 따라 치는 목적은 **그 모델이 틀린 곳을 찾는 것**입니다.
실험 카드의 `labs/` 코드에서는 테스트 빈칸(`___`)에 내 예측을 넣습니다. 실행 오류·오타·환경 문제를 제외한 뒤 값 비교가 실패했다면 그 예측은 반증된 것이고, 통과했다면 이번 실험 범위에서만 살아남은 것입니다. Q14·Q15는 빈칸 테스트가 아니라 격리한 서버에서 SQL/CLI 동작을 관찰합니다.

## 진행 가능한 카드와 순서

기본 실험 경로는 Q00 → Q01 → Q02 → Q03입니다. Q04–Q13에는 각 주제의 **첫 따라 하기** 구간이 있지만, frontmatter의 `planned`는 전체 교안이 완성되지 않았다는 뜻입니다. Q14·Q15는 데이터 서버 실험의 시작이고, Q16–Q20은 JVM 진단·C++ 메모리 도구·DB 운영을 더 깊게 관찰합니다. Q21–Q23은 PostgreSQL PITR/replication failover와 Valkey Sentinel failover를, Q24는 복구 절차의 table-top·game day 설계를 다룹니다. 새 Q25–Q29는 배포·schema migration·요청 재시도·관측/부하·최소 권한의 공백을 개별 실험으로 보완하고, Q30은 이 항목들을 tabletop과 승인된 non-production 팀 훈련으로 연결합니다. Q31은 Java/JVM 서비스의 요청 신뢰성을 직접 관찰합니다. Q27은 Python 기준 실험이며 Q31과 비교할 수 있지만, 둘은 Q31의 필수 선수 과목이 아닙니다. Q28의 사용자 지표·제한 부하는 별도 주제입니다. 각 카드의 범위와 미검증 조건을 확인하세요.

## 작업 환경과 필요한 도구

실습은 **IntelliJ IDEA를 기본 작업 환경**으로 삼습니다. 저장소가 공개되어 있다면 GitHub의 **Code → Download ZIP**으로 교안·도구를 내려받아 별도의 비공개 작업 폴더에 풀고, IntelliJ IDEA의 **File → Open**으로 그 폴더를 여세요. ZIP 사본은 Git 원격이 없어 공개 저장소로 실습 내용을 push할 수 없습니다. 개인 예측과 노트는 작업 폴더 안에도 두지 말고 별도의 비공개 폴더나 Obsidian vault에 기록합니다.

- **공통 경로:** JDK 25, GNU Make 3.81, `uv`, Python 3.14, LLVM 23이 필요합니다. IntelliJ에서 Python 파일을 편집할 때는 Python 플러그인도 설치합니다.
- **Gradle:** 저장소의 Gradle Wrapper가 Gradle 9를 실행하므로 전역 Gradle 설치는 필요하지 않습니다. 처음 실행할 때 Gradle 배포판이나 의존성을 다운로드할 수 있습니다.
- **선택 경로:** CMake는 Q08 등 CMake 실험에서, Docker 호환 컨테이너 런타임은 Q14·Q15·Q19–Q23·Q26·Q29에서 필요합니다. Q18은 LLVM `clang++`와 지원되는 sanitizer runtime을 사용합니다. Q24·Q30의 non-production team drill에는 서비스 소유자가 승인한 훈련 환경과 담당자가 별도로 필요하며, 승인되지 않은 production 장애 주입은 하지 않습니다. IdeaVim, Obsidian, CLion, AI 채팅은 선택 사항입니다.
- `make doctor`로 설치된 도구의 버전을 확인합니다. `make setup`은 Python 의존성·Gradle 작업을 준비하며 다운로드할 수 있지만 JDK·Make·LLVM 등 시스템 도구를 전부 설치해 주지는 않습니다.
- Makefile의 LLVM 기본 경로 `/opt/homebrew/opt/llvm/bin`은 Apple Silicon Homebrew 기준입니다. LLVM이 다른 곳에 설치됐다면 `LLVM_BIN`을 지정해야 합니다. Windows/Linux 및 다른 설치 조합은 여기서 검증되지 않았습니다.
- GitHub 저장소와 Pages가 공개 상태라면 커밋된 파일뿐 아니라 Git 이력도 공개됩니다. 저장소의 `notes/`와 `labs/`에 개인 기록이나 예측을 추가하지 마세요.

## 처음 시작하는 순서

처음이라면 아래 순서만 따라오세요. 모든 용어나 실행 경로를 한 번에 이해할 필요는 없습니다. 화면에서 막힌 지점과 실행 결과를 기록해 두면 다음 단계로 이어갈 수 있습니다.

1. **IntelliJ에서 작업 복사본 열기**: IntelliJ IDEA의 **File → Open**으로 별도 비공개 작업 복사본을 엽니다. 공개 저장소는 읽기용 기준본으로 남겨 두고, 공개본에 예측을 입력하지 않습니다. Q00은 편집기·도구 준비와 첫 예측→실행→판정 한 바퀴를 연습하는 카드입니다. Q 번호는 카드 번호이고 `H1`, `H2`는 생각해 볼 항목입니다. 표기가 낯설면 [[reading-first-experiment-cards|처음 실험 카드의 표기와 코드 읽기]]를 옆에 둡니다. IntelliJ에서 `[[...]]` 링크가 열리지 않으면 Project 창에서 작업 복사본의 `notes/quests/Q00-start-here.md`를 찾으세요.
2. **작업 파일 위치 알기**: 작업 복사본의 `notes/quests/`에는 읽을 카드, `labs/`에는 직접 입력할 실험 코드가 있습니다. 경로는 저장소 루트(`runtime-journey/`) 기준입니다. 개인 예측·질문·코넬 노트·zettel은 저장소 밖의 개인 비공개 보관함에 둡니다. 코드를 입력하라고 카드가 안내하기 전에는 `labs/`를 고치지 않습니다.
3. **개인 가설 기록 만들기**: 별도의 비공개 폴더나 Obsidian vault에 `Q00 가설` 노트를 만듭니다. 저장소의 `notes/_templates/hypothesis.md`는 형식을 참고하는 공개 템플릿일 뿐, 개인 노트를 저장소 안에 만들지 않습니다. Obsidian에서는 개인 vault 안에 새 노트를 만들고 템플릿 형식을 직접 옮기거나 필요한 항목을 작성하세요. `quest`에는 카드 번호·제목이나 공개 카드 URL을 적습니다. 모르면 모른다고 적어도 됩니다. 이 기록과 예측은 학습자가 직접 씁니다.
4. **H1 하나부터 시작**: 예측 표에 H1만 옮겨 `내 예측`과 `근거`를 씁니다. 아직 실행하지 않은 H2–H5는 미리 채우지 않습니다. 카드의 H1 명령을 실행하고 출력과 판정을 기록한 뒤에야 H2로 갑니다.
5. **질문마다 반복**: Q00에서 매번 현재 H 하나만 예측하고, 카드에 대응하는 명령을 저장소 루트의 IntelliJ 내장 터미널에서 실행하고, `실제`와 판정을 기록합니다. H1·H2 뒤에는 카드의 환경 준비 단계를 거친 다음 H3–H5를 진행합니다. `make setup`은 Python 환경을 맞추고 Gradle 작업을 하며 필요한 다운로드가 생길 수 있으므로 실행 전에 이를 확인하세요. 이미 준비됐는지 불확실하면 설치를 반복하기 전에 카드의 `make doctor` 안내를 확인합니다.
6. **오류와 예측 불일치 구분**: 컴파일·수집 오류, 오타, 잘못된 디렉터리, 도구 준비 문제는 예측이 틀렸다는 증거가 아닙니다. H5의 `make check`가 성공해도 실제 테스트 수가 0이면 예측을 시험한 테스트가 없을 수 있습니다. 종료 상태와 출력의 수집 수, `make blanks`를 따로 기록하세요. H2의 `make -n`도 재귀 Makefile 명령을 실행할 수 있으므로 카드의 주의를 먼저 읽습니다.
7. **틀린 부분에서 배우기**: 정상적으로 실행된 값이 예측과 다르면 곧바로 예측 칸을 고치지 않습니다. 먼저 내 예측과 실제, 예측을 만든 모델의 문장, 그 문장과 맞지 않는 카드의 원문 절을 찾습니다. 그 뒤 `어긋난 곳`과 `고친 모델`을 적고, 바뀐 모델로 변형 하나를 다시 예측합니다. IDE AI에는 예측·실제와 읽은 절을 알려 주고 “정답을 말하지 말고 다음 확인 질문을 해 줘”라고 요청할 수 있습니다.
8. **다음 카드로 이동하기**: Q00 다음은 Q01 → Q02 → Q03입니다. 각 카드에서 같은 과정을 반복하되, `labs/` 코드 입력과 실행 명령은 해당 카드 지시를 따릅니다. Q01 이후 `make q Q=01`처럼 실행하는 명령도 저장소 루트에서 입력합니다. 각 카드의 추가 질문은 한 번에 하나씩 선택하면 됩니다.
9. **질문과 복습 남기기**: 타이핑 중 떠오른 질문은 개인 보관함의 inbox에 짧게 남깁니다. 원문을 읽고 정리할 때는 개인 Cornell 노트, 실험 뒤 살아남거나 고친 주장은 개인 zettel에 기록합니다. 저장소의 `notes/`에 개인 기록을 만들지 마세요. 처음부터 모든 종류의 노트를 만들 필요는 없습니다.

Q04–Q13은 주제별 첫 실험부터 해 볼 수 있지만 전체 교안은 계획 단계입니다. Q14·Q15는 PostgreSQL·Valkey 시작 실험이고 Q19·Q20은 각각 질의/운영 진단과 메모리/복구를 확장합니다. Q21은 PostgreSQL PITR, Q22는 PostgreSQL streaming replication failover, Q23은 Valkey Sentinel failover를 격리 환경에서 진행합니다. Q16·Q17은 JVM 진단, Q18은 C++ 객체 수명과 sanitizer를 다룹니다. Q25는 배포·롤백, Q26은 schema migration, Q27은 Python timeout·retry·멱등성, Q28은 관측·제한 부하, Q29는 최소 권한을 작은 실험으로 연습합니다. Q31은 Java/JVM에서 같은 요청 신뢰성 문제와 thread dump를 관찰하며, Q27 뒤 비교 카드로 진행할 수 있지만 Q27·Q28은 필수 선행 조건이 아닙니다. Q24와 Q30은 각각 복구와 변경·운영 대응을 tabletop 및 승인된 훈련으로 연결합니다. 어떤 단일 카드도 해당 기술 전체나 실무 숙련을 한 번에 가르치지 않습니다. Q04–Q13의 남은 범위는 아래 [[#Q04–Q13 계획 카드가 아직 미완성인 이유|계획표]]에서 확인할 수 있습니다.

한 실험이 끝나면 개인 가설 노트의 남은 질문을 확인하고, 카드의 비틀어 보기를 다음 실험으로 삼으세요. `make check`와 `make notes`는 현재 작업 복사본의 파일만 점검하며 저장소 밖의 개인 보관함은 읽지 않습니다. 이 명령은 개별 예측 실험을 대신하지 않습니다. 검사 결과에 개인 기록이 없다고 표시되어도 공개본에 기록을 옮겨 넣지 마세요.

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
| Q10 GC와 메모리 | JVM 가비지 컬렉션, CPython 참조 횟수·순환 GC, C 객체 수명과 메모리 관리 | 첫 CPython 실험 제공; JVM heap/JFR 진단은 [[Q16-jvm-memory-diagnostics|Q16]], C++ lifetime·sanitizer는 [[Q18-cpp-memory-and-sanitizers|Q18]]에서 별도 실습. 세 실행 모델을 하나의 카드가 완성하지는 않음 |
| Q11 예외 구현 | Java 예외 테이블, Python 예외 테이블, LLVM 예외 처리 표현과 호출 비용 | Java class-file 관찰 제공; Python·LLVM 표현과 예외/비예외 경로 비용이 남음 |
| Q12 동시성과 메모리 모델 | Java Memory Model, free-threaded CPython, LLVM atomic ordering | Java `join()` 첫 실험 제공; JMM·thread dump 심화는 [[Q17-jvm-concurrency-diagnostics|Q17]], C++ race 도구 관찰은 [[Q18-cpp-memory-and-sanitizers|Q18]]. CPython/LLVM 모델 비교는 여전히 남음 |
| Q13 패키징과 배포 | Java JAR·`jlink`, Python wheel, C 실행 파일과 플랫폼 의존성 | 현재 JAR 목록 확인 제공; Python/C 산출물과 대상 환경에서의 배포 검증이 남음 |

위 표에서 “첫 실험 제공”은 문서에 따라 할 작은 실험이 있다는 뜻이지 전체 카드의 완성이나 모든 도구 동작의 검증을 뜻하지 않습니다. 코드가 있는 구간은 학습자가 직접 입력하고 결과를 예측한 뒤 실행합니다. Q18은 C++ lifetime·RAII와 sanitizer의 첫 실험이며, C++ 언어·표준 라이브러리·템플릿·빌드·디버깅 전반을 다루는 완성 코스가 아닙니다.

## 개인 비공개 보관함의 기록 종류
아래는 저장소 안의 경로가 아니라 **개인 보관함 안에서 사용할 기록 종류**입니다.

| 기록 종류 | 무엇 | 언제 |
|---|---|---|
| inbox | 떠오른 질문 한 줄 | 타이핑하는 중 언제든 |
| hypothesis | 내 모델 → 예측 → 판정 → 고친 모델 | 실험 카드마다 하나 (돌리기 전에 시작) |
| Cornell note | 원문 한 절: Cue(질문) · Notes · Summary | 예측이 틀렸거나, 맞았는데 이유를 모를 때 |
| zettel | 주장 하나 | 실험으로 살아남거나 고쳐진 뒤 |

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
| 16 | [[Q16-jvm-memory-diagnostics|Q16 JVM 메모리 진단과 JFR]] | JVM · `jcmd` · JFR · NMT | 선택 심화 |
| 17 | [[Q17-jvm-concurrency-diagnostics|Q17 JVM 동시성 진단]] | JMM · `jcmd` · thread dump | 선택 심화 |
| 18 | [[Q18-cpp-memory-and-sanitizers|Q18 C++ 객체 수명과 sanitizer]] | C++ · Clang · ASan/UBSan/TSan | 선택 심화 |
| 19 | [[Q19-postgresql-query-plans-and-operations|Q19 PostgreSQL 질의 계획과 운영 진단]] | PostgreSQL · EXPLAIN · vacuum · backup/restore | 선택 심화 |
| 20 | [[Q20-valkey-memory-and-recovery|Q20 Valkey 메모리 압력과 복구 진단]] | Valkey · eviction · RDB/AOF | 선택 심화 |
| 21 | [[Q21-postgresql-pitr|Q21 PostgreSQL WAL 아카이빙과 PITR]] | PostgreSQL · base backup · WAL archive | 선택 심화 |
| 22 | [[Q22-postgresql-streaming-replication-failover|Q22 PostgreSQL streaming replication과 failover]] | PostgreSQL · standby · manual promote | 선택 심화 |
| 23 | [[Q23-valkey-sentinel-failover|Q23 Valkey Sentinel과 failover]] | Valkey · Sentinel · quorum | 선택 심화 |
| 24 | [[Q24-incident-recovery-game-day|Q24 복합 장애 대응과 복구 game day]] | JVM · PostgreSQL · Valkey · RTO/RPO | 선택 심화·훈련 설계 |
| 25 | [[Q25-deployment-and-rollback|Q25 배포·상태 확인·롤백]] | artifact · readiness · rollback | 선택 실험 |
| 26 | [[Q26-database-migration|Q26 PostgreSQL schema migration]] | expand · backfill · contract | 선택 실험 |
| 27 | [[Q27-timeout-retry-idempotency|Q27 timeout·retry·멱등성]] | HTTP · 결과 불확정 · 중복 방지 | 선택 실험 |
| 28 | [[Q28-observability-and-load|Q28 사용자 지표·관측성과 제한된 부하]] | SLI · logs/metrics/traces · latency | 선택 실험 |
| 29 | [[Q29-postgresql-least-privilege|Q29 PostgreSQL 최소 권한]] | role · authentication · authorization | 선택 실험 |
| 30 | [[Q30-practical-team-drill|Q30 변경·운영·장애 대응 통합 훈련]] | tabletop · evidence · team drill | 훈련 설계 |
| 31 | [[Q31-java-jvm-service-reliability|Q31 Java/JVM 서비스 요청 신뢰성과 스레드 진단]] | JDK `HttpServer` · timeout · idempotency · `jcmd` | 선택 실험 |

## 지도 (스펙 목차)
- 언어 규칙: [[jls-map|JLS-map]] (19장) · [[pyref-map|PyRef-map]] (10장)
- 실행 규칙과 구현: [[jvms-map|JVMS-map]] (7장) · [[cpython-map]] · [[llvm-map]] (C 표준 포함)
- 데이터베이스 서버: [[postgresql-map|PostgreSQL-map]] (모델링·MVCC·락·메모리·운영) · [[valkey-map|Valkey-map]] (자료구조·명령 실행·메모리·영속성)

## 도구 치트시트
- 편집기: [[tool-ideavim]] (IntelliJ용, 선택) · [[tool-nvim]] (독립 Neovim 실행)
- 빌드: [[tool-make]] · [[tool-gradle]] · [[tool-uv]] · [[tool-cmake]]
- 실행·컴파일 도구: [[tool-jvm]] · [[tool-cpython]] · [[tool-llvm]]
