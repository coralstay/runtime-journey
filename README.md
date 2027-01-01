# runtime-journey

**Runtime Journey는 공개 가능한 교안과 실험 도구의 기준·백업 저장소**입니다. Java/JVM, Python/CPython, C/Clang·LLVM의 실행 경로와 PostgreSQL·Valkey 서버 동작을 예측과 실험으로 살펴봅니다. LLVM은 언어 런타임이 아니라 컴파일러 도구 모음이며, LLVM IR은 컴파일 중간 표현입니다.
런타임과 구현을 공부하면 소스 코드와 실행 결과 사이의 계층을 추적하고, 디버깅·성능·메모리·동시성 문제에서 **언어가 보장하는 의미와 특정 버전에서 관찰한 구현 동작**을 구분할 수 있습니다. 이것은 특정 결과를 외우기보다 원인을 좁히는 소프트웨어·컴퓨터공학의 기본 훈련입니다.
카드의 코드를 직접 따라 치고 테스트 빈칸(`___`)에 **내 예측**을 넣습니다. PostgreSQL·Valkey는 격리 서버에서 관찰합니다. Make, Gradle, uv, CMake와 `javap`, `jcmd`, JFR, `dis`, `clang++` sanitizer, SQL, `valkey-cli` 같은 도구도 실행 경로를 확인하는 데 사용합니다.

처음 방문했다면 [웹 온보딩 페이지](https://coralstay.github.io/runtime-journey/)에서 학습 이유·도구·경로를 살펴본 뒤, [상세 시작 안내](notes/00-START-HERE.md)를 따라가세요. 저장소와 Pages가 공개 배포되면 그 안의 모든 추적 파일과 Git 이력은 누구나 볼 수 있습니다. 실제 예측·개인 학습 기록은 별도의 비공개 보관함에, 예측을 채운 실습 코드는 별도의 비공개 작업 복사본에 두세요.

---

## 1. 공부하는 방법

```
 ┌─ 카드 읽기 ────────── notes/quests/Q03-evaluation-order.md: 왜, H 표, 따라 칠 코드     (Claude가 준비)
 │      ↓
 │  내 모델 적기 ──────── 개인 비공개 보관함/Q03 가설.md: 원문 보기 전에, 지금 생각대로
 │      ↓
 │  예측 적기 ─────────── H마다 내 예측과 근거
 │      ↓
 │  따라 치기 ─────────── 비공개 작업 복사본의 labs/에서 입력, 질문은 개인 보관함 inbox로
 │      ↓
 │  돌리기 ────────────── make q Q=03   실행 오류를 먼저 제외한 뒤 expected(내 예측)와 실제 비교
 │      ↓
 │  판정 ────────────── ✓ ✗ △, 틀린 곳마다 "어긋난 곳"과 "고친 모델"
 │      ↓       ↖
 │  틀린 곳만 원문 ────── 카드의 "읽을 곳" → 코넬 노트.  막히면 IDE AI에게 "힌트 2단계"
 │      ↓
 │  zettel ─────────── 살아남거나 고쳐진 주장 하나, 다른 실행 경로의 노트와 잇기
 │      ↓
 └─ 비틀어 보기 ──────── 카드 끝의 변형으로 새 예측 → 다시
```

| 누가 | 무엇을 |
|---|---|
| **나** | 비공개 작업 복사본에서 타이핑하고, 별도 비공개 보관함에 모델·예측·판정·노트를 기록 |
| **IDE AI** (IntelliJ AI Assistant / Junie) | 반증을 돕는 튜터. **예측보다 결과를 먼저 말하지 않고**, 틀린 곳에서 모델의 어느 문장이 깨졌는지 묻고, 절 번호로 근거를 댑니다(`AGENTS.md`). |
| **Claude Code** | 실험 카드(따라 칠 코드와 H 표), 지도, 치트시트, 실험 도구 (`CLAUDE.md`) |

## 2. 어떤 프로그램을 여나

| 프로그램 | 여는 곳 | 용도 |
|---|---|---|
| **IntelliJ IDEA** (기본 작업 공간) | 비공개 작업 복사본의 루트 | Java(Gradle 자동 가져오기), Python(**Python 플러그인 설치 필요**), Makefile, 내장 터미널, **AI 채팅** |
| IdeaVim (선택 플러그인) | IntelliJ 편집기 안 | IntelliJ에서 Vim 모드·Dot Formula로 편집. [안내](notes/50-tools/tool-ideavim.md) |
| PostgreSQL 19 · Valkey 8 (선택) | Docker 로컬 격리 컨테이너 | Q14·Q15 시작, Q19·Q20 진단, Q21–Q23 복구, Q26·Q29 schema·권한 실험 |
| **Obsidian** (선택) | 저장소 밖의 개인 비공개 보관함 | 학습 기록·링크 그래프. 프로젝트의 `notes/`를 개인 기록용 보관함으로 쓰지 않습니다. |
| CLion (선택) | 비공개 작업 복사본의 `labs/llvm/` | Q08(CMake)부터 C 디버깅이 필요할 때 |

- **실습은 IntelliJ IDEA에서 진행합니다.** 저장소의 공개본은 교안·도구의 기준점으로 두고, 실습 코드를 입력할 별도 비공개 작업 복사본을 IntelliJ에서 엽니다. 공개 작업본에 예측을 채우거나 개인 노트를 추가하지 마세요.
- 화면 배치 추천: IntelliJ 편집기와 내장 터미널을 기본으로 사용하고, 개인 비공개 보관함은 필요하면 별도 창의 Obsidian에서 엽니다. IdeaVim을 쓴다면 [IdeaVim 안내](notes/50-tools/tool-ideavim.md)를 IntelliJ 오른쪽 분할에 고정합니다. [시작 절차](notes/quests/Q00-start-here.md)를 참고하세요.
- IdeaVim은 IntelliJ 편집기 안에서 동작합니다. AI 튜터 채팅도 IntelliJ에서 그대로 사용합니다.
- PyCharm은 필요 없습니다. IntelliJ IDEA + Python 플러그인으로 Java와 Python을 한 창에서 다룹니다.
- Python 인터프리터는 `make setup` 뒤에 생기는 `.venv/bin/python`(3.14), `labs/cpython`은 Sources Root로 지정합니다.
- AI 규칙 파일: AI Assistant는 `.aiassistant/rules/tutor.md`, Junie는 `.junie/guidelines.md`. 둘 다 `AGENTS.md`의 사본입니다(`make ai-rules`). IDE 버전에 따라 위치가 다를 수 있어 Q00에서 확인합니다.

### 필요한 도구
- 공통 실습: IntelliJ IDEA, JDK 25, GNU Make 3.81, `uv`, Python 3.14, LLVM 23. 저장소에 포함된 Gradle Wrapper가 Gradle 9를 실행하므로 별도 전역 Gradle 설치는 필요하지 않습니다.
- IntelliJ에서 Python 파일을 편집할 때는 Python 플러그인이 필요합니다. `make doctor`는 JDK·Gradle Wrapper·`uv`/Python·LLVM·Make를 확인합니다.
- CMake는 Q08 등 후속 카드에서, Docker 호환 컨테이너 런타임은 선택 실험 Q14·Q15·Q19–Q23·Q26·Q29에서 필요합니다. Q18은 LLVM `clang++`와 지원되는 ASan·UBSan·TSan runtime을 사용합니다. Q24와 Q30은 직접 서비스 장애를 주입하지 않는 훈련 카드이며, 실제 staging/game day에는 조직이 승인한 환경과 담당자가 별도로 필요합니다. IdeaVim, Obsidian, CLion, IDE AI 기능은 선택 사항입니다.
- `make setup`은 Python 의존성과 Gradle 작업을 준비하며 다운로드가 발생할 수 있지만, `uv`, JDK, Make, LLVM 같은 시스템 도구 자체를 모두 설치해 주지는 않습니다. 첫 실행에는 네트워크가 필요할 수 있습니다.
- LLVM 경로 기본값은 macOS Apple Silicon Homebrew의 `/opt/homebrew/opt/llvm/bin`입니다. 다른 설치 위치에서는 `LLVM_BIN`을 지정해야 합니다. Windows/Linux 및 다른 도구 조합은 이 안내에서 검증되지 않았습니다.

## 3. 처음 시작
저장소가 공개되어 있다면 GitHub의 **Code → Download ZIP**으로 교안을 내려받아 별도의 비공개 작업 폴더에 풀고, **IntelliJ IDEA에서 그 폴더를 엽니다**. ZIP 사본은 공개 원격 저장소로 push할 수 없습니다. 카드는 [웹 온보딩](https://coralstay.github.io/runtime-journey/) 또는 `notes/00-START-HERE.md`에서 열고, **[Q00 준비와 IDE](notes/quests/Q00-start-here.md)**부터 시작합니다. Q00은 질문 하나씩 예측→실행→기록·판정하도록 안내합니다. `make setup`과 `make check`를 먼저 몰아서 실행하지 말고, 환경 준비와 점검은 Q00의 순서에 따르세요.
`Q00`, `H1`, `___`, 코드 파일 경로 같은 표기가 낯설다면 먼저 [처음 실험 카드의 표기와 코드 읽기](notes/50-tools/reading-first-experiment-cards.md)를 읽어 보세요.
IntelliJ에서 Vim 방식으로 편집하려면 [IdeaVim 안내](notes/50-tools/tool-ideavim.md)를 오른쪽 편집기 분할에 열고 탭을 고정해 두세요. 별도 Neovim 실행 안내는 [Neovim 편집 치트시트](notes/50-tools/tool-nvim.md)에 있습니다.

마크다운 파일명은 `~/Learning`의 번호와 영문 하이픈 관례를 따릅니다. 시작 문서는 `00-START-HERE.md`, 실험 카드는 `Qnn-영문-주제.md`, 지도·도구 문서는 소문자 하이픈 이름입니다. 파일을 옮겨도 카드 식별자 `Q00`–`Q31`, frontmatter의 `id`, `make q Q=nn` 사용법은 바뀌지 않습니다. 이전 파일 경로를 즐겨찾기나 외부 문서에 저장했다면 새 경로로 갱신하세요. Obsidian 내부 링크는 한국어 표시명을 유지합니다.

## 4. 폴더 구성
```
runtime-journey/
├─ README.md  AGENTS.md(AI 튜터 규칙)  CLAUDE.md
├─ Makefile                  ← 모든 명령의 입구. Q01의 교재이기도 함
├─ settings.gradle.kts       ← Gradle 루트 (labs/jvm 을 :jvm 으로 포함)
├─ pyproject.toml  uv.lock   ← Python 실습과 LLVM 테스트 (uv, pytest)
├─ labs/                     ← ✍️ 카드를 보며 내가 타이핑하는 곳 (처음엔 도구만 있음)
│  ├─ jvm/      src/main/java/journey/support/Trace.java   src/test/java/journey/support/Bytecode.java
│  ├─ cpython/  support/trace.py  support/bytecode.py
│  ├─ llvm/     tests/conftest.py   (ir · clang_warnings · run_c 픽스처)
│  └─ build/    make/  gradle/  tests/
├─ notes/                    ← 공개 교안·지도·도구 문서 (개인 vault 아님)
│  ├─ 00-START-HERE.md
│  ├─ quests/        Q00 … Q31 실험 카드 (Qnn-영문-주제.md)
│  ├─ 00-inbox/      질문 기록용 디렉터리 구조; 실제 개인 질문은 저장소 밖에 기록
│  ├─ 10-hypothesis/ 가설 기록용 디렉터리 구조; 실제 개인 예측은 저장소 밖에 기록
│  ├─ 20-cornell/    원문 노트용 디렉터리 구조; 실제 개인 노트는 저장소 밖에 기록
│  ├─ 30-zettel/     zettel용 디렉터리 구조; 실제 개인 zettel은 저장소 밖에 기록
│  ├─ 40-maps/       스펙·개념 지도 (JLS, JVMS, PyRef, LLVM, PostgreSQL, Valkey)
│  ├─ 50-tools/      치트시트: make, gradle, uv, cmake, ideavim, nvim, jvm, cpython, llvm
│  └─ _templates/    hypothesis, cornell, zettel, inbox
└─ tools/CheckNotes.java     ← 이 작업 복사본 안 notes/ 점검 도구
```

## 5. 따라 치기와 예측 빈칸
실험 카드는 파일 경로와 코드를 함께 보여 줍니다. IntelliJ로 연 **비공개 작업 복사본**의 `labs/`에 파일을 만들고 직접 입력합니다. 빈칸을 채운 실습 코드와 그 결과도 개인 학습 자료로 취급하고 공개 저장소에 push하지 마세요. Q14·Q15의 SQL/CLI 명령은 개인 예측을 별도 보관함에 적은 뒤 격리 서버에서 실행합니다. 질문도 개인 보관함의 inbox에 기록합니다.

```java
assertEquals(___, EvaluationOrder.compoundSavesLeft());   // Java 2  ← ___ 를 내 예측으로 바꿔 친다
```
- 빈칸을 그대로 두면 테스트 코드가 유효하지 않습니다(Java와 C는 컴파일 오류, Python은 문법 오류가 날 수 있음). `make blanks`가 남은 빈칸을 찾아 줍니다.
- 테스트가 실패하면 먼저 컴파일·수집 오류, 오타, 경로, 환경 문제인지 확인합니다. 유효한 실험에서 값 비교가 실패한 경우 `expected`가 내 예측이고 `but was`가 실제입니다.
- 값 비교가 어긋났을 때 바로 고치지 않습니다. 가설 기록에 "어긋난 곳"과 "고친 모델"을 먼저 쓰고, 그다음 `// Hn 예측 <내 예측> → 관찰 <실제>`처럼 흔적을 남기며 고칩니다. 커밋 기록이 모델이 바뀐 기록이 됩니다.
- 실험 도구: `journey.support.Trace`(평가 순서 기록), `journey.support.Bytecode.opcodesOf`(바이트코드 명령 목록), Python `support.trace` / `support.bytecode`, LLVM 테스트의 `ir` / `clang_warnings` / `run_c` 픽스처, 데이터베이스 카드의 `psql` / `valkey-cli`.

## 6. IDE AI에게 묻는 법 (예)
| 상황 | 이렇게 묻기 |
|---|---|
| 예측을 구체적으로 못 하겠다 | "Java 9를 예측하려면 내 모델에서 무엇을 정해야 해? 힌트 1단계" |
| 값 비교가 실패했다 | "Java 9에서 내 예측은 [내가 적은 순서]였고 관찰값은 [실행 결과]야. 실행 오류를 배제한 뒤 내 모델 어디가 깨졌는지 질문으로 짚어 줘" |
| 원문을 찾고 싶다 | "Java 9, JLS 어느 절 어느 문장을 읽어야 해? 힌트 2단계" |
| 초록인데 찜찜하다 | "C 2가 맞았는데, 우연히 맞은 건지 따져 줘" |
| 궁금한 게 생겼다 | "이 질문을 테스트 하나로 바꾸려면?" |
| 노트 점검 | "내 비공개 보관함의 Q03 가설 내용을 붙여 넣을 테니 리뷰해 줘" |
| 정말 막혔다 | "답 알려줘" (채팅에만 나오고 파일은 바뀌지 않습니다) |
| 계획 카드 확장 | Claude Code에게: "Q04의 첫 실험을 보존하면서 남은 학습 범위를 완성해줘" |

## 7. 명령 (`make`만 쳐도 목록이 나옵니다)
| 명령 | 하는 일 |
|---|---|
| `make q Q=03` | 실험 카드 하나의 테스트를 JVM·CPython·C/LLVM 경로에서 실행한다. 한 경로가 실패해도 나머지를 계속 실행한다 |
| `make blanks` | 아직 예측을 넣지 않은 빈칸 |
| `make javap C=journey.q02.Add` | JVM 바이트코드 |
| `make dis F=labs/cpython/q02/add.py` | CPython 바이트코드 |
| `make ir F=labs/llvm/q02/add.c O=-O2` | LLVM IR (`O=-O0`이 기본) |
| `make test-jvm` / `make test-py` / `make test-llvm` | JVM·Python·C/LLVM 실험 테스트 |
| `make notes` | 현재 작업 복사본의 `notes/`만 점검. 별도 개인 보관함은 읽거나 검사하지 않음 |
| `make check` | 커밋 전에 전부 확인 |

권장 기본 순서는 Q00 → Q01 → Q02 → Q03입니다. Q04–Q13에는 주제별 첫 실험이 있지만 전체 교안은 계획 상태입니다. 관심사에 따라 [JVM 메모리 Q10 → Q16](notes/quests/Q10-gc-and-memory.md), [JVM 동시성 Q12 → Q17](notes/quests/Q12-concurrency-and-memory-model.md), Java/JVM 서비스 신뢰성은 Python 기준 실험 [Q27](notes/quests/Q27-timeout-retry-idempotency.md) 뒤 Java 비교 실험 [Q31](notes/quests/Q31-java-jvm-service-reliability.md)을 선택하고, 사용자 지표·제한 부하는 별도 실험 [Q28](notes/quests/Q28-observability-and-load.md)에서 다룹니다. Q27·Q28은 Q31의 필수 선수 과목이 아닙니다. 그 밖에 [C++ 수명·sanitizer Q18](notes/quests/Q18-cpp-memory-and-sanitizers.md), [PostgreSQL Q14 → Q19 → Q21 → Q22 → Q26 → Q29](notes/quests/Q14-postgresql-modeling-and-concurrency.md), [Valkey Q15 → Q20 → Q23](notes/quests/Q15-valkey-data-structures-and-memory.md), [배포 Q13 → Q25 → Q26](notes/quests/Q13-packaging-and-deployment.md), [복합 장애 Q24 → 통합 훈련 Q30](notes/quests/Q24-incident-recovery-game-day.md)로 이어갈 수 있습니다. `make q`는 JVM·CPython·C/LLVM 실습 테스트를 실행할 뿐이며, PostgreSQL·Valkey 카드는 Docker 격리 환경에서 직접 관찰합니다.

### 심화 경로의 범위

- **JVM 운영 진단:** Q16은 heap·JFR·NMT를, Q17은 JMM·원자성·thread dump를 작은 로컬 프로세스에서 연습합니다. 운영 장애 진단은 반복 수집·부하·배포 환경까지 필요합니다.
- **C++ 메모리:** Q18은 scope/lifetime·RAII·ASan·UBSan·TSan의 기본 관찰과 도구 한계를 다룹니다. C++ 전체 언어, 동시성 라이브러리, 성능 최적화 과정을 완성하지는 않습니다.
- **PostgreSQL:** Q19는 실행 계획·인덱스·통계·vacuum·논리 dump/restore, Q21은 한 컨테이너 안의 base backup/WAL PITR, Q22는 내부 network에서 비동기 replica의 관찰·수동 promote를 실험합니다. 독립 백업 보관·보안·자동 failover·다중 호스트·실제 부하와 복구 목표 검증은 포함하지 않습니다.
- **Valkey:** Q20은 memory/eviction·RDB/AOF 재시작, Q23은 Sentinel의 quorum·primary 승격을 격리 환경에서 관찰합니다. split-brain partition 실험, 외부 백업, 실제 client 통합과 데이터 durability 보장은 포함하지 않습니다.
- **Incident recovery:** Q24는 SLI·MTD·RTO/RPO를 정의하고 table-top → 격리 실험 → 승인된 non-production game day로 연결합니다. 실제 production fault injection은 기본 실습이 아니며 서비스 소유자 승인·abort 기준·rollback/restore 담당자가 없는 경우 진행하지 않습니다.
- **배포·데이터 변경:** Q25는 loopback 서비스의 release 전환·롤백 모델, Q26은 PostgreSQL expand/backfill/contract와 앱 호환성을 작은 테이블로 실험합니다. 이들만으로 다중 인스턴스 배포·대형 테이블 migration·무중단 변경을 검증하지 않습니다.
- **요청 신뢰성·관측:** Q27은 Python loopback HTTP에서 timeout 뒤 결과 불확정성과 멱등성, Q28은 요청량·오류·latency 및 제한된 동시 부하를 실험합니다. Q31은 Java/JVM의 같은 요청 신뢰성 문제를 JDK `HttpServer`, worker thread와 `jcmd` thread dump로 관찰합니다. durable exactly-once 처리·production SLO·용량을 보장하지 않습니다.
- **보안·협업:** Q29는 PostgreSQL local disposable server에서 최소 권한을, Q30은 Q25–Q29를 연결하는 tabletop/승인된 non-production 훈련과 증거 기반 평가를 다룹니다. 네트워크 보안 전체나 실제 팀·production 역량을 카드만으로 입증하지 않습니다.

이 경로들은 앞서 확인한 실무 공백을 각각 연습할 수 있게 보강하지만, 몇 개의 카드만으로 업무 투입 가능한 숙련이나 운영 권한을 보장하지 않습니다. representative workload, 실제 관측성, 코드 리뷰, 조직 승인 아래 반복하는 incident·restore drill이 별도로 필요합니다. 각 카드의 예측·실제 결과·개인 평가 기록은 공개 저장소 밖에 둡니다.

## 8. 개인 학습 기록
가설·예측·실제 결과·코넬 노트·zettel·inbox는 **저장소 밖의 개인 비공개 보관함**에 둡니다. 저장소의 `_templates/`는 형식 참고용이며 개인 기록을 여기에 추가하지 않습니다. 보관함을 Obsidian으로 관리한다면 별도의 vault로 열고, 저장소의 `notes/`를 vault로 지정하지 마세요.

`make notes`는 현재 작업 복사본의 `notes/`만 검사하므로 외부 보관함을 점검하지 않습니다. 이 검사에 개인 기록을 포함시키려고 저장소로 옮기지 마세요. 공개 저장소에 반영할 변경은 개인 결과를 제거한 교안·도구 개선만 검토한 뒤 별도로 선별합니다.
