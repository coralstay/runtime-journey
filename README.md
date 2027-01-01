# runtime-journey

**JVM의 Java 실행, CPython의 Python 실행, Clang/LLVM의 C 컴파일 경로와 PostgreSQL·Valkey 서버 구조를 실험하는 학습 저장소**입니다. LLVM은 언어 런타임이 아니라 컴파일러 도구 모음이며, LLVM IR은 컴파일 중간 표현입니다.
실험 카드의 코드를 직접 따라 치고 테스트의 빈칸(`___`)에 **내 예측**을 넣습니다. PostgreSQL·Valkey 카드에서는 격리 서버에 질의해 관찰합니다.
먼저 모델과 근거를 기록하고 실험 뒤 원문(JLS, JVMS, Python 언어 참조, C 표준, PostgreSQL·Valkey 문서)으로 확인합니다. 언어·표준이 보장하는 의미와 특정 컴파일러·인터프리터·서버 버전에서 관찰한 구현 동작을 구분합니다.
빌드 도구(Make, Gradle, uv, CMake)와 관찰 명령(`javap`, `jcmd`, `dis`, `clang -emit-llvm`, SQL, `valkey-cli` …)도 같은 방식으로 익힙니다.

처음 방문했다면 [웹 온보딩 페이지](https://coralstay.github.io/runtime-journey/)에서 공통 순서와 선택형 학습 경로를 살펴본 뒤, [상세 시작 안내](notes/00-START-HERE.md)를 따라가세요. GitHub Pages는 공개 승인 후 배포 설정을 마치면 사용할 수 있습니다.

---

## 1. 공부하는 방법

```
 ┌─ 카드 읽기 ────────── notes/quests/Q03-evaluation-order.md: 왜, H 표, 따라 칠 코드     (Claude가 준비)
 │      ↓
 │  내 모델 적기 ──────── 10-hypothesis/Q03 가설.md: 원문 보기 전에, 지금 생각대로    (학습 기록)
 │      ↓
 │  예측 적기 ─────────── H마다 내 예측과 근거
 │      ↓
 │  따라 치기 ─────────── 카드 코드를 labs/에 타이핑, 빈칸 ___ 에 예측   ← 떠오른 질문은 00-inbox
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
| **나** | 모델과 예측, 타이핑, 판정, 코넬 노트, zettel, 회고 |
| **IDE AI** (IntelliJ AI Assistant / Junie) | 반증을 돕는 튜터. **예측보다 결과를 먼저 말하지 않고**, 틀린 곳에서 모델의 어느 문장이 깨졌는지 묻고, 절 번호로 근거를 댑니다(`AGENTS.md`). |
| **Claude Code** | 실험 카드(따라 칠 코드와 H 표), 지도, 치트시트, 실험 도구 (`CLAUDE.md`) |

## 2. 어떤 프로그램을 여나

| 프로그램 | 여는 곳 | 용도 |
|---|---|---|
| **IntelliJ IDEA** (메인) | `runtime-journey/` 루트 | Java(Gradle 자동 가져오기), Python(**Python 플러그인 설치 필요**), Makefile, 터미널, **AI 채팅** |
| IdeaVim (선택 플러그인) | IntelliJ 편집기 안 | IntelliJ에서 Vim 모드·Dot Formula로 편집. [안내](notes/50-tools/tool-ideavim.md) |
| PostgreSQL 19 · Valkey 8 (선택) | Docker 로컬 격리 컨테이너 | Q14·Q15 SQL/CLI 실험. 데이터베이스 서비스와 메모리 모델 학습 |
| **Obsidian** | `runtime-journey/notes/` | 카드 읽기, 노트 쓰기, 링크 그래프 |
| CLion (선택) | `runtime-journey/labs/llvm/` | Q08(CMake)부터 C 디버깅이 필요할 때 |

- 화면 배치 추천: 왼쪽 Obsidian(실험 카드와 학습 기록), 오른쪽 IntelliJ. IdeaVim을 쓴다면 IntelliJ 편집기를 좌우 분할하고 오른쪽에 [IdeaVim 안내](notes/50-tools/tool-ideavim.md)를 고정한 채 왼쪽에서 실험 코드를 편집합니다. [시작 절차](notes/quests/Q00-start-here.md)를 참고하세요.
- IdeaVim은 IntelliJ 편집기 안에서 동작합니다. AI 튜터 채팅도 IntelliJ에서 그대로 사용합니다.
- PyCharm은 필요 없습니다. IntelliJ IDEA + Python 플러그인으로 Java와 Python을 한 창에서 다룹니다.
- Python 인터프리터는 `make setup` 뒤에 생기는 `.venv/bin/python`(3.14), `labs/cpython`은 Sources Root로 지정합니다.
- AI 규칙 파일: AI Assistant는 `.aiassistant/rules/tutor.md`, Junie는 `.junie/guidelines.md`. 둘 다 `AGENTS.md`의 사본입니다(`make ai-rules`). IDE 버전에 따라 위치가 다를 수 있어 Q00에서 확인합니다.

## 3. 처음 시작
```bash
cd ~/Projects-jetbrain/runtime-journey
```
그다음 Obsidian에서 `notes/00-START-HERE.md`를 열고 **[Q00 준비와 IDE](notes/quests/Q00-start-here.md)**부터 시작합니다. Q00은 각 질문을 하나씩 예측→실행→기록·판정하도록 안내합니다. `make setup`과 `make check`를 먼저 몰아서 실행하지 말고, 환경 준비와 점검은 Q00에서 지정한 순서에 따르세요.
`Q00`, `H1`, `___`, 코드 파일 경로 같은 표기가 낯설다면 먼저 [처음 실험 카드의 표기와 코드 읽기](notes/50-tools/reading-first-experiment-cards.md)를 읽어 보세요.
IntelliJ에서 Vim 방식으로 편집하려면 [IdeaVim 안내](notes/50-tools/tool-ideavim.md)를 오른쪽 편집기 분할에 열고 탭을 고정해 두세요. 별도 Neovim 실행 안내는 [Neovim 편집 치트시트](notes/50-tools/tool-nvim.md)에 있습니다.

마크다운 파일명은 `~/Learning`의 번호와 영문 하이픈 관례를 따릅니다. 시작 문서는 `00-START-HERE.md`, 실험 카드는 `Qnn-영문-주제.md`, 지도·도구 문서는 소문자 하이픈 이름입니다. 파일을 옮겨도 카드 식별자 `Q00`–`Q15`, frontmatter의 `id`, `make q Q=nn` 사용법은 바뀌지 않습니다. 이전 파일 경로를 즐겨찾기나 외부 문서에 저장했다면 새 경로로 갱신하세요. Obsidian 내부 링크는 한국어 표시명을 유지합니다.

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
├─ notes/                    ← Obsidian vault
│  ├─ 00-START-HERE.md
│  ├─ quests/        Q00 … Q15 실험 카드 (Qnn-영문-주제.md)
│  ├─ 00-inbox/      ✍️ 떠오른 질문
│  ├─ 10-hypothesis/ ✍️ 가설 기록 (실험 카드마다 하나)
│  ├─ 20-cornell/    ✍️ 원문 한 절 {jls,jvms,pyref,cpython,llvm,build}
│  ├─ 30-zettel/     ✍️ 주장 하나
│  ├─ 40-maps/       스펙·개념 지도 (JLS, JVMS, PyRef, LLVM, PostgreSQL, Valkey)
│  ├─ 50-tools/      치트시트: make, gradle, uv, cmake, ideavim, nvim, jvm, cpython, llvm
│  └─ _templates/    hypothesis, cornell, zettel, inbox
└─ tools/CheckNotes.java     ← 노트 점검과 가설 판정 집계
```

## 5. 따라 치기와 예측 빈칸
실험 카드는 파일 경로와 코드를 함께 보여 줍니다. `labs/`의 해당 경로에 파일을 만들고 **복사하지 말고 직접 칩니다.** Q14·Q15의 SQL/CLI 명령은 예측을 적은 뒤 격리 서버에서 실행합니다. 치다가 "어, 이건 왜?" 싶으면 그 자리에서 `00-inbox`에 한 줄 남깁니다.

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
| 노트 점검 | "내 가설 노트 Q03 가설 리뷰해 줘" |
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
| `make notes` | 노트 점검 + 실험 카드 상태, 가설 판정 집계(✓ ✗ △), 스펙 진행률 |
| `make check` | 커밋 전에 전부 확인 |

권장 기본 순서는 Q00 → Q01 → Q02 → Q03입니다. Q04–Q13의 문서에는 주제별 첫 따라 하기 실험이 추가되어 있지만, 전체 카드 상태는 아직 계획이며 심화 범위까지 완성되지는 않았습니다. Q14·Q15는 별도 서버 실험으로 선택해 진행합니다. `make q`는 해당 JVM·CPython·C/LLVM 카드의 자동 테스트만 실행하고, Q14·Q15는 격리한 PostgreSQL/Valkey에 직접 질의해 관찰합니다. Q04–Q13의 수동 첫 실험은 예측을 기록하고 카드의 명령을 직접 수행합니다.

## 8. 노트 규칙
- **학습 기록(가설)** (`10-hypothesis/`): 실험 카드마다 `Qnn 가설`. 내 모델 → 예측 표(H, 예측, 근거, 실제, 판정) → 어긋난 곳 → 고친 모델 → 남은 질문.
  verdict가 `틀림`·`부분`인데 "고친 모델"이 비어 있으면 `make notes`가 알려 줍니다.
- **코넬 노트** (`20-cornell/`): 원문 한 절에 하나. 이름은 `jls-15.7`, `jvms-6.5`, `pyref-6.16`, `c-6.5`, `cpython-binary-op`, `llvm-add`처럼. Cue에는 틀린 예측에서 생긴 질문을 먼저 적습니다.
  코넬 노트를 쓰면 장 지도에서 그 절을 `- [x] §15.7 … → [[jls-15.7]]`로 체크합니다. `make notes`가 확인합니다.
- **zettel** (`30-zettel/`): 주장 하나. 이름은 `YYYYMMDDHHmm 한 문장 주장`. 실험으로 살아남거나 고쳐진 것만 씁니다. **다른 실행 경로의 노트와 잇는 것**이 핵심입니다.
- **inbox** (`00-inbox/`): 질문 한 줄. 실험(H 추가), 원문(코넬), 답(zettel) 중 하나로 처리하고 지웁니다.
- 원문은 짧게만 인용하고 URL을 남깁니다.
