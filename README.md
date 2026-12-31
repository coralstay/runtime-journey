# runtime-journey

**내가 가진 JVM · CPython · LLVM 모델이 틀린 곳을 찾는 학습 저장소**입니다.
퀘스트 카드의 코드를 직접 따라 치면서, 테스트의 빈칸(`___`)에 **내 예측**을 넣고 돌립니다. **빨간 테스트 = 내 모델이 틀린 곳**입니다.
틀린 곳만 원문(JLS, JVMS, Python 언어 참조, C 표준, LLVM LangRef)으로 확인하고, 고친 모델을 노트로 남깁니다.
빌드 도구(Make, Gradle, uv, CMake)와 런타임 관찰 명령(`javap`, `jcmd`, `dis`, `clang -emit-llvm`, `opt` …)도 같은 방식으로 익힙니다.

---

## 1. 공부하는 방법

```
 ┌─ 카드 읽기 ────────── notes/quests/Q03 평가 순서.md: 왜, H 표, 따라 칠 코드     (Claude가 준비)
 │      ↓
 │  내 모델 적기 ──────── 10-hypothesis/Q03 가설.md: 원문 보기 전에, 지금 생각대로    (내가)
 │      ↓
 │  예측 적기 ─────────── H마다 내 예측과 근거
 │      ↓
 │  따라 치기 ─────────── 카드 코드를 labs/에 타이핑, 빈칸 ___ 에 예측   ← 떠오른 질문은 00-inbox
 │      ↓
 │  돌리기 ────────────── make q Q=03   빨강: expected(내 예측) but was(실제)
 │      ↓
 │  판정 ────────────── ✓ ✗ △, 틀린 곳마다 "어긋난 곳"과 "고친 모델"
 │      ↓       ↖
 │  틀린 곳만 원문 ────── 카드의 "읽을 곳" → 코넬 노트.  막히면 IDE AI에게 "힌트 2단계"
 │      ↓
 │  zettel ─────────── 살아남거나 고쳐진 주장 하나, 다른 런타임 노트와 잇기
 │      ↓
 └─ 비틀어 보기 ──────── 카드 끝의 변형으로 새 예측 → 다시
```

| 누가 | 무엇을 |
|---|---|
| **나** | 모델과 예측, 타이핑, 판정, 코넬 노트, zettel, 회고 |
| **IDE AI** (IntelliJ AI Assistant / Junie) | 반증을 돕는 튜터. **예측보다 결과를 먼저 말하지 않고**, 틀린 곳에서 모델의 어느 문장이 깨졌는지 묻고, 절 번호로 근거를 댑니다(`AGENTS.md`). |
| **Claude Code** | 퀘스트 카드(따라 칠 코드와 H 표), 지도, 치트시트, 실험 도구 (`CLAUDE.md`) |

## 2. 어떤 프로그램을 여나

| 프로그램 | 여는 곳 | 용도 |
|---|---|---|
| **IntelliJ IDEA** (메인) | `runtime-journey/` 루트 | Java(Gradle 자동 가져오기), Python(**Python 플러그인 설치 필요**), Makefile, 터미널, **AI 채팅** |
| **Obsidian** | `runtime-journey/notes/` | 카드 읽기, 노트 쓰기, 링크 그래프 |
| CLion (선택) | `runtime-journey/labs/llvm/` | Q08(CMake)부터 C 디버깅이 필요할 때 |

- 화면 배치 추천: 왼쪽 Obsidian(카드와 가설 노트), 오른쪽 IntelliJ(타이핑과 터미널).
- PyCharm은 필요 없습니다. IntelliJ IDEA + Python 플러그인으로 Java와 Python을 한 창에서 다룹니다.
- Python 인터프리터는 `make setup` 뒤에 생기는 `.venv/bin/python`(3.14), `labs/cpython`은 Sources Root로 지정합니다.
- AI 규칙 파일: AI Assistant는 `.aiassistant/rules/tutor.md`, Junie는 `.junie/guidelines.md`. 둘 다 `AGENTS.md`의 사본입니다(`make ai-rules`). IDE 버전에 따라 위치가 다를 수 있어 Q00에서 확인합니다.

## 3. 처음 시작
```bash
cd ~/Projects-jetbrain/runtime-journey
make setup      # Python 가상환경(.venv) + Gradle 내려받기
make doctor     # 도구와 버전 확인
make check      # 아직 타이핑한 것이 없으니 테스트 0개, 노트 점검 통과면 정상
```
그다음 Obsidian에서 `notes/Home.md`를 열고 **[Q00 준비와 IDE](notes/quests/Q00%20준비와%20IDE.md)**부터 시작합니다.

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
│  ├─ Home.md
│  ├─ quests/        Q00 … Q13 퀘스트 카드
│  ├─ 00-inbox/      ✍️ 떠오른 질문
│  ├─ 10-hypothesis/ ✍️ 가설 노트 (퀘스트마다 하나)
│  ├─ 20-cornell/    ✍️ 원문 한 절 {jls,jvms,pyref,cpython,llvm,build}
│  ├─ 30-zettel/     ✍️ 주장 하나
│  ├─ 40-maps/       스펙 지도 (JLS 19장, JVMS 7장, PyRef 10장의 모든 절 + CPython·LLVM 개념 지도)
│  ├─ 50-tools/      치트시트: make, gradle, uv, cmake, jvm, cpython, llvm
│  └─ _templates/    hypothesis, cornell, zettel, inbox
└─ tools/CheckNotes.java     ← 노트 점검과 가설 판정 집계
```

## 5. 따라 치기와 예측 빈칸
카드의 코드 블록은 모두 `파일: \`labs/…\`` 줄 바로 아래에 있습니다. 그 경로에 파일을 만들고 **복사하지 말고 직접 칩니다.** 치다가 "어, 이건 왜?" 싶으면 그 자리에서 `00-inbox`에 한 줄 남깁니다.

```java
assertEquals(___, EvaluationOrder.compoundSavesLeft());   // J2  ← ___ 를 내 예측으로 바꿔 친다
```
- 빈칸을 그대로 두면 컴파일(Java)이나 실행(Python)이 안 됩니다. `make blanks`가 남은 빈칸을 찾아 줍니다.
- 빨간 테스트: `expected: <6> but was: <12>`에서 **expected가 내 예측**입니다.
- 틀렸을 때 값을 바로 고치지 않습니다. 가설 노트에 "어긋난 곳"과 "고친 모델"을 먼저 쓰고, 그다음 `// J2 예측 6 → 실제 12`처럼 흔적을 남기며 고칩니다. 커밋 기록이 모델이 바뀐 기록이 됩니다.
- 실험 도구: `journey.support.Trace`(평가 순서 기록), `journey.support.Bytecode.opcodesOf`(바이트코드 명령 목록), Python `support.trace` / `support.bytecode`, LLVM 테스트의 `ir` / `clang_warnings` / `run_c` 픽스처.

## 6. IDE AI에게 묻는 법 (예)
| 상황 | 이렇게 묻기 |
|---|---|
| 예측을 구체적으로 못 하겠다 | "J9를 예측하려면 내 모델에서 무엇을 정해야 해? 힌트 1단계" |
| 빨강이 나왔다 | "J9 예측 [array, index, rhs] 였는데 실제는 [array, index]. 내 모델 어디가 깨졌는지 질문으로 짚어 줘" |
| 원문을 찾고 싶다 | "J9, JLS 어느 절 어느 문장을 읽어야 해? 힌트 2단계" |
| 초록인데 찜찜하다 | "C2가 맞았는데, 우연히 맞은 건지 따져 줘" |
| 궁금한 게 생겼다 | "이 질문을 테스트 하나로 바꾸려면?" |
| 노트 점검 | "내 가설 노트 Q03 가설 리뷰해 줘" |
| 정말 막혔다 | "답 알려줘" (채팅에만 나오고 파일은 바뀌지 않습니다) |
| 다음 퀘스트 | Claude Code에게: "Q04 퀘스트 카드 만들어줘" |

## 7. 명령 (`make`만 쳐도 목록이 나옵니다)
| 명령 | 하는 일 |
|---|---|
| `make q Q=03` | 퀘스트 하나의 테스트를 세 런타임에서. 하나가 빨개도 나머지까지 돌린다 |
| `make blanks` | 아직 예측을 넣지 않은 빈칸 |
| `make javap C=journey.q02.Add` | JVM 바이트코드 |
| `make dis F=labs/cpython/q02/add.py` | CPython 바이트코드 |
| `make ir F=labs/llvm/q02/add.c O=-O2` | LLVM IR (`O=-O0`이 기본) |
| `make test-jvm` / `make test-py` / `make test-llvm` | 런타임별 테스트 |
| `make notes` | 노트 점검 + 퀘스트 상태, 가설 판정 집계(✓ ✗ △), 스펙 진행률 |
| `make check` | 커밋 전에 전부 확인 |

자세한 명령은 `notes/50-tools/`의 치트시트에 있습니다.

## 8. 노트 규칙
- **가설 노트** (`10-hypothesis/`): 퀘스트마다 `Qnn 가설`. 내 모델 → 예측 표(H, 예측, 근거, 실제, 판정) → 어긋난 곳 → 고친 모델 → 남은 질문.
  verdict가 `틀림`·`부분`인데 "고친 모델"이 비어 있으면 `make notes`가 알려 줍니다.
- **코넬 노트** (`20-cornell/`): 원문 한 절에 하나. 이름은 `jls-15.7`, `jvms-6.5`, `pyref-6.16`, `c-6.5`, `cpython-binary-op`, `llvm-add`처럼. Cue에는 틀린 예측에서 생긴 질문을 먼저 적습니다.
  코넬 노트를 쓰면 장 지도에서 그 절을 `- [x] §15.7 … → [[jls-15.7]]`로 체크합니다. `make notes`가 확인합니다.
- **zettel** (`30-zettel/`): 주장 하나. 이름은 `YYYYMMDDHHmm 한 문장 주장`. 실험으로 살아남거나 고쳐진 것만 씁니다. **다른 런타임의 노트와 잇는 것**이 핵심입니다.
- **inbox** (`00-inbox/`): 질문 한 줄. 실험(H 추가), 원문(코넬), 답(zettel) 중 하나로 처리하고 지웁니다.
- 원문은 짧게만 인용하고 URL을 남깁니다.
