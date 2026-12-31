# runtime-journey

**같은 질문을 JVM · CPython · LLVM 세 런타임에서 직접 확인하는 학습 저장소**입니다.
예를 들어 "`f() + g()`에서 무엇이 먼저 불리나?"를 Java 스펙(JLS), Python 언어 참조, C 표준과 LLVM IR에서 각각 읽고, 직접 코드를 쳐서 확인하고, 노트로 남깁니다.
빌드 도구(Make, Gradle, uv, CMake)와 런타임 관찰 명령(`javap`, `jcmd`, `dis`, `clang -emit-llvm`, `opt` …)도 함께 익힙니다.

---

## 1. 공부하는 방법

```
 ┌─ 퀘스트 카드 읽기 ──── notes/quests/Q03 평가 순서.md      (Claude가 준비)
 │      ↓
 │  원문 읽기 ─────────── 지도에서 절을 찾아 읽고, 떠오른 것은 00-inbox에
 │      ↓
 │  직접 타이핑 ──────── labs/ 껍데기의 건너뛰기 표시를 지우고 코드와 테스트 작성  (내가)
 │      ↓       ↖
 │  막히면 IDE AI에게 ── "힌트 1단계", "이 절 어디 읽어?", "리뷰해 줘"   (AI 크레딧)
 │      ↓
 │  노트 ────────────── 코넬 노트 + zettel, 다른 런타임의 노트와 잇기     (내가)
 │      ↓
 └─ 확인 ────────────── make q Q=03 → make check → 커밋
```

| 누가 | 무엇을 |
|---|---|
| **나** | 원문 읽기, 실습 코드와 테스트 본문, 코넬 노트와 zettel, 회고 |
| **IDE AI** (IntelliJ AI Assistant / Junie) | 튜터: 질문, 근거(절 번호와 URL), 단계별 힌트, 질문 형태의 리뷰. **정답을 대신 쓰지 않습니다**(`AGENTS.md`). |
| **Claude Code** | 퀘스트 카드와 껍데기(테스트 이름과 힌트), 지도, 치트시트, 도구 관리 (`CLAUDE.md`) |

## 2. 어떤 프로그램을 여나

| 프로그램 | 여는 곳 | 용도 |
|---|---|---|
| **IntelliJ IDEA** (메인) | `runtime-journey/` 루트 | Java(Gradle 자동 가져오기), Python(**Python 플러그인 설치 필요**), Makefile, 터미널, **AI 채팅** |
| **Obsidian** | `runtime-journey/notes/` | 노트 읽기와 쓰기, 링크 그래프 |
| CLion (선택) | `runtime-journey/labs/llvm/` | Q08(CMake)부터 C 디버깅이 필요할 때. 그 전에는 IntelliJ에서 C 파일을 텍스트로 편집해도 충분합니다. |

- PyCharm은 필요 없습니다. IntelliJ IDEA + Python 플러그인으로 Java와 Python을 한 창에서 다룹니다. 그래야 AI에게 물을 때 두 언어를 함께 비교할 수 있습니다.
- IntelliJ에서 Python 인터프리터는 `make setup` 뒤에 생기는 `.venv/bin/python`(3.14)으로 지정합니다.
- AI 규칙 파일: AI Assistant는 `.aiassistant/rules/tutor.md`, Junie는 `.junie/guidelines.md`를 읽습니다. 둘 다 `AGENTS.md`의 사본입니다(`make ai-rules`). IDE 버전에 따라 규칙 파일을 읽는 위치가 다를 수 있으니, Q00에서 AI에게 규칙을 물어 확인합니다.

## 3. 처음 시작
```bash
cd ~/Projects-jetbrain/runtime-journey
make setup      # Python 가상환경(.venv) + Gradle 내려받기
make doctor     # 도구와 버전 확인
make check      # 모든 테스트 "건너뜀", 노트 점검 통과면 정상
```
그다음 Obsidian에서 `notes/Home.md`를 열고 **[Q00 준비와 IDE](notes/quests/Q00%20준비와%20IDE.md)**부터 시작합니다.

## 4. 폴더 구성
```
runtime-journey/
├─ README.md  AGENTS.md(AI 튜터 규칙)  CLAUDE.md
├─ Makefile                  ← 모든 명령의 입구. Q01의 교재이기도 함
├─ settings.gradle.kts       ← Gradle 루트 (labs/jvm 을 :jvm 으로 포함)
├─ pyproject.toml  uv.lock   ← Python 실습과 LLVM 테스트 (uv, pytest)
├─ labs/                     ← ✍️ 내가 타이핑하는 곳
│  ├─ jvm/      src/main/java/journey/q02/Add.java ...   src/test/java/journey/q02/AddTest.java ...
│  ├─ cpython/  q02/add.py ...   tests/test_q02_add.py ...
│  ├─ llvm/     q02/add.c ...    tests/test_q02_add_ir.py ...   (C → LLVM IR)
│  └─ build/    make/Makefile    tests/test_q01_build_tools.py   (빌드 도구 실습)
├─ notes/                    ← Obsidian vault
│  ├─ Home.md
│  ├─ quests/    Q00 … Q13 퀘스트 카드
│  ├─ 00-inbox/  10-cornell/{jls,jvms,pyref,cpython,llvm,build}/  20-zettel/   ← ✍️ 내 노트
│  ├─ 30-maps/   스펙 지도 (JLS 19장, JVMS 7장, PyRef 10장의 모든 절 + CPython·LLVM 개념 지도)
│  ├─ 40-tools/  치트시트: make, gradle, uv, cmake, jvm, cpython, llvm
│  └─ _templates/ cornell, zettel, inbox
└─ tools/CheckNotes.java     ← 노트 점검
```

## 5. 껍데기 쓰는 법
퀘스트를 시작하면 해당 파일의 **건너뛰기 표시를 지웁니다**. 그러면 테스트가 실패하고, 그때부터 직접 채웁니다.

| 언어 | 건너뛰기 표시 | 테스트 본문 |
|---|---|---|
| Java | 클래스 위 `@Disabled("Q02를 시작할 때 이 줄을 지운다")` | `fail("TODO(Q02) 직접 작성");` |
| Python / LLVM | 파일 위 `pytestmark = pytest.mark.skip(...)` | `pytest.fail("TODO(Q02) 직접 작성")` |

- 테스트 이름(`@DisplayName`, 함수 이름)이 **확인할 질문**입니다. 주석은 힌트입니다.
- 실험 도구가 준비되어 있습니다: `journey.support.Trace`(평가 순서 기록), `journey.support.Bytecode`(바이트코드 명령 목록), Python `support.trace` / `support.bytecode`, LLVM 테스트의 `ir` / `clang_warnings` 픽스처.
- `make todo`로 남은 TODO를 퀘스트별로 볼 수 있습니다.

## 6. IDE AI에게 묻는 법 (예)
| 상황 | 이렇게 묻기 |
|---|---|
| 어디서부터 읽을지 모르겠다 | "Q03 질문 2번을 보려면 JLS 어디를 읽어야 해? 힌트 2단계" |
| 테스트를 어떻게 쓸지 모르겠다 | "`precedenceIsNotOrder` 테스트, 힌트 3단계" |
| 결과가 예상과 다르다 | "Python에서 `arr()[i()] = f()` 순서가 Java와 다른데, 왜인지 근거 절을 알려 줘" |
| 다 썼다 | "내 `EvaluationOrderTest` 리뷰해 줘" / "내 코넬 노트 `jls-15.7` 리뷰해 줘" |
| 정말 막혔다 | "정답 보여줘" (채팅에만 나오고 파일은 바뀌지 않습니다) |
| 다음 퀘스트 | Claude Code에게: "Q04 퀘스트 카드 만들어줘" |

## 7. 명령 (`make`만 쳐도 목록이 나옵니다)
| 명령 | 하는 일 |
|---|---|
| `make q Q=03` | 퀘스트 하나의 테스트를 세 런타임에서 실행 |
| `make javap C=journey.q02.Add` | JVM 바이트코드 |
| `make dis F=labs/cpython/q02/add.py` | CPython 바이트코드 |
| `make ir F=labs/llvm/q02/add.c O=-O2` | LLVM IR (`O=-O0`이 기본) |
| `make test-jvm` / `make test-py` / `make test-llvm` | 런타임별 테스트 |
| `make notes` | 노트 점검 + 퀘스트와 스펙 진행률 |
| `make todo` | 남은 TODO |
| `make check` | 커밋 전에 전부 확인 |

자세한 명령은 `notes/40-tools/`의 치트시트에 있습니다.

## 8. 노트 규칙
- **코넬 노트** (`10-cornell/`): 스펙 한 절에 하나. 이름은 `jls-15.7`, `jvms-6.5`, `pyref-6.16`, `c-6.5`, `cpython-binary-op`, `llvm-add`처럼 짓습니다. Cue(질문), Notes(인용, 풀이, 실험 결과), Summary(세 줄)로 씁니다.
- **zettel** (`20-zettel/`): 개념 하나에 하나. 이름은 `YYYYMMDDHHmm 한 문장 주장`. **다른 런타임의 노트와 잇는 것**이 이 저장소의 핵심입니다.
- 코넬 노트를 쓰면 장 지도에서 그 절을 `- [x] §15.7 … → [[jls-15.7]]`로 체크합니다. `make notes`가 확인합니다.
- 원문은 짧게만 인용하고 URL을 남깁니다.
