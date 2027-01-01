---
type: quest
id: Q01
status: todo
runtimes: [build]
---
# Q01 빌드 도구: Make, Gradle, uv

> [[00-START-HERE|Home]] · 이전 [[Q00-start-here|Q00 준비와 IDE]] · 다음 [[Q02-same-addition-three-execution-paths|Q02 같은 덧셈, 세 실행 경로]]

## 왜
이 실험은 JVM·CPython·C 실행에 앞서 쓰는 서로 다른 도구를 비교합니다. Gradle은 JVM 프로젝트의 빌드를 조정하고, `uv`는 Python 프로젝트의 환경·의존성과 명령 실행을 관리하며, Make는 규칙에 따라 명령을 실행합니다. C 소스의 컴파일은 Clang이 수행하고 Make/CMake는 그 빌드 과정을 조정합니다.
도구마다 역할은 다르지만, 이 카드가 비교하는 핵심은 **입력·의존성·작업 규칙으로부터 어떤 작업을 언제 수행하는가**입니다. 이 모델을 작은 사례로 확인합니다.

## 읽을 곳 (틀린 예측이 나오면)
| 도구 | 원문 | 치트시트 |
|---|---|---|
| Make | [GNU Make §2 An Introduction to Makefiles](https://www.gnu.org/software/make/manual/html_node/Introduction.html), [§4.6 Phony Targets](https://www.gnu.org/software/make/manual/html_node/Phony-Targets.html) | [[tool-make]] |
| Gradle | [Build Lifecycle](https://docs.gradle.org/current/userguide/build_lifecycle.html), [Task Configuration Avoidance](https://docs.gradle.org/current/userguide/task_configuration_avoidance.html) | [[tool-gradle]] |
| uv | [Projects](https://docs.astral.sh/uv/concepts/projects/) (`pyproject.toml`, lock, venv) | [[tool-uv]] |

## 0. 기본 개념과 타이핑 전에

- Make의 target, prerequisite, recipe와 수정 시각은 작업 필요성을 판단하는 핵심 용어입니다. `.PHONY`와 파일 target의 차이는 H4·H5를 예측한 뒤 GNU Make 문서에서 확인합니다.
- Gradle에는 초기화·구성·실행이라는 단계가 있고, task 등록·구성·실행은 서로 다른 사건입니다. H6–H8의 `println` 표식을 각 명령에서 예측한 뒤 Gradle Build Lifecycle과 Lazy Configuration 문서를 읽습니다.
- `uv run`은 프로젝트 환경을 찾아 명령을 실행하지만, `uv`는 Python 언어 구현이나 컴파일러가 아닙니다.

1. `10-hypothesis/`에 `Q01 가설` 노트를 hypothesis 템플릿으로 만듭니다. `quest: "[[Q01-build-tools-make-gradle-uv|Q01 빌드 도구 Make Gradle uv]]"`
2. **내 모델**: "Make는 언제 다시 만드나", "Gradle 빌드 스크립트의 코드는 언제 실행되나"를 지금 생각대로 적습니다.
3. 아래 H를 예측 표에 옮기고 예측과 근거를 채웁니다.

| H | 상황 |
|---|---|
| H1 | 처음 `make`를 치면 `out/GREETING.txt`의 내용은? |
| H2 | 바로 다시 `make`를 치면 `tr`을 또 실행하나? |
| H3 | 원본의 수정 시각이 결과물보다 뒤가 되면 다시 만드나? |
| H4 | 폴더에 `clean`이라는 파일이 있을 때 `make clean`이 `out/`을 지우나? (`.PHONY` 없음) |
| H5 | `.PHONY: clean`을 넣은 뒤 H4 테스트는 초록일까 빨강일까? |
| H6 | `gradle help`만 실행해도 빌드 스크립트 맨 위의 `println`이 찍히나? |
| H7 | `gradle help`만 실행해도 `tasks.register("hello") { … }` 블록 안의 `println`이 찍히나? |
| H8 | `gradle hello`를 실행하면 그 블록 안의 `println`이 찍히나? |
| H9 | `uv run`이 쓰는 파이썬의 `sys.prefix`는 `.venv`로 끝나나? |

## 질문을 더 만드는 법
한 번에 한 질문만 고르고, **변경한 조건 → 예측 → 관찰 방법 → 근거가 될 원문** 순서로 적습니다. 아래 질문은 결과를 정해 두지 않습니다.

- Make에서 prerequisite를 둘로 늘리고 그중 하나만 수정하면 어떤 recipe가 실행될까? `make -n`의 명령과 두 파일의 수정 시각을 함께 확인하면 무엇을 구분할 수 있을까? (H2–H3, GNU Make의 “How Make Works”)
- recipe 안의 명령 하나가 실패하면 다음 recipe 명령과 호출한 테스트는 어떻게 될까? 격리한 사본에서 실패 종료 코드를 만들고 Make 출력·프로세스 종료 코드·Python 예외를 각각 관찰해 보세요.
- Gradle task를 다른 task의 dependency로 등록하면 `help`와 실제 실행에서 구성 표식이 어떻게 달라질까? 등록과 실행을 구분해 Build Lifecycle 및 Task Configuration Avoidance 문서와 대조하세요.
- `uv run`에서 `sys.executable`, `sys.prefix`, `VIRTUAL_ENV`를 함께 출력하면 무엇을 확인할 수 있을까? 저장소 밖의 임의 폴더에서 실행했을 때와 비교하고, 환경 선택이 lock 파일의 역할과 같은 질문인지 구분하세요.

## 1. 따라 치기: Make
이 카드에 나오는 실습 파일과 하위 폴더는 저장소에 아직 없을 수 있습니다. IntelliJ Project 창에서 필요한 폴더를 **New → Directory**로 만들거나, 저장소 루트 터미널에서 다음 명령으로 폴더만 준비합니다. 그다음 아래 각 `파일:` 경로에 파일을 직접 만들고 내용을 입력하세요.

```bash
mkdir -p labs/build/make/src labs/build/gradle labs/build/tests
```

파일: `labs/build/make/src/greeting.txt`
```text
hello, make
```

파일: `labs/build/make/Makefile` (명령 줄은 **탭**으로 시작합니다)
```make
# Q01 실습 Makefile
OUT := out

# 첫 번째 대상이 기본 대상이다. "make" 만 치면 이것을 만든다.
$(OUT)/GREETING.txt: src/greeting.txt
	@mkdir -p $(OUT)
	tr a-z A-Z < $< > $@

clean:
	rm -rf $(OUT)
```
손으로 먼저 확인해 봅니다: `make -C labs/build/make`, 한 번 더, `make -C labs/build/make clean`.

## 2. 따라 치기: Gradle
루트 빌드와 섞이지 않게 **따로 떨어진 작은 Gradle 프로젝트**를 만듭니다. 실행은 루트의 `./gradlew -p labs/build/gradle …`로 합니다.

파일: `labs/build/gradle/settings.gradle.kts`
```kotlin
rootProject.name = "q01-gradle"
```

파일: `labs/build/gradle/build.gradle.kts`
```kotlin
println("[configure] build script")

tasks.register("hello") {
    println("[configure] hello")
    doLast {
        println("hello from gradle")
    }
}
```
손으로 확인: `./gradlew -p labs/build/gradle -q help`, `./gradlew -p labs/build/gradle -q hello`

## 3. 따라 치기: 테스트
`___` 자리에 **가설 노트에 적은 예측**을 넣습니다. 비워 두면 실행되지 않습니다(`make blanks`로 찾을 수 있습니다).
테스트는 `labs/build/make/out/`을 삭제하고 다시 만듭니다. 그 안에는 보존할 파일을 두지 마세요. `labs/build/make/clean`이 이미 있으면 테스트를 시작하지 않고 파일을 지우지도 않습니다.

파일: `labs/build/tests/test_q01_build_tools.py`
```python
"""Q01 빌드 도구. 빈칸 자리에 내 예측을 쓴다. 비교 실패 전에 실행 오류를 먼저 확인한다."""

import os
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
MAKE_DIR = ROOT / "labs/build/make"
GRADLE_DIR = ROOT / "labs/build/gradle"
OUT = MAKE_DIR / "out/GREETING.txt"


def run(*cmd, cwd=MAKE_DIR):
    return subprocess.run(cmd, cwd=cwd, capture_output=True, text=True, check=True)


def gradle(*args):
    return run(str(ROOT / "gradlew"), "-p", str(GRADLE_DIR), "-q", "--console=plain", *args, cwd=ROOT)


def setup_function():
    if (MAKE_DIR / "clean").exists():
        raise FileExistsError("실습 디렉터리에 이미 clean 파일이 있습니다")
    run("make", "clean")  # 테스트마다 out/ 이 없는 상태에서 시작


# ---------------------------------------------------------------- Make

def test_q01_h1_first_build():
    run("make")
    assert OUT.read_text() == ___  # H1 (줄바꿈까지)


def test_q01_h2_second_run():
    run("make")
    again = run("make")
    assert ("tr a-z A-Z" in again.stdout) == ___  # H2


def test_q01_h3_newer_source():
    run("make")
    source = MAKE_DIR / "src/greeting.txt"
    before = source.stat()
    later = OUT.stat().st_mtime + 5
    try:
        os.utime(source, (later, later))  # 원본을 결과물보다 5초 뒤로
        assert ("tr a-z A-Z" in run("make").stdout) == ___  # H3
    finally:
        os.utime(source, ns=(before.st_atime_ns, before.st_mtime_ns))


def test_q01_h4_file_named_clean():
    run("make")
    marker = MAKE_DIR / "clean"
    marker.touch(exist_ok=False)
    try:
        run("make", "clean")
        assert (not OUT.exists()) == ___  # H4 out/ 이 지워졌나?
    finally:
        marker.unlink()


# ---------------------------------------------------------------- Gradle

def test_q01_h6_script_body_runs_on_help():
    assert ("[configure] build script" in gradle("help").stdout) == ___  # H6


def test_q01_h7_register_block_on_help():
    assert ("[configure] hello" in gradle("help").stdout) == ___  # H7


def test_q01_h8_register_block_on_hello():
    out = gradle("hello").stdout
    assert ("[configure] hello" in out) == ___  # H8
    assert "hello from gradle" in out


# ---------------------------------------------------------------- uv

def test_q01_h9_uv_uses_project_venv():
    r = run("uv", "run", "python", "-c", "import sys; print(sys.prefix)", cwd=ROOT)
    assert r.stdout.strip().endswith(".venv") == ___  # H9
```

## 4. 돌리고 판정하기
아래 테스트 코드의 `___`를 모두 자기 예측으로 채운 뒤 실행합니다. `make q`가 종료 코드 0으로 끝나더라도 Q01의 Python 테스트가 실제로 수집됐는지 확인하세요. 테스트 파일이 없거나 테스트를 찾지 못하면 통과한 실험이 아닙니다.

```bash
uv run pytest --collect-only -q labs/build/tests/test_q01_build_tools.py
make q Q=01
```
- Q01에는 기본적으로 H1–H4와 H6–H9를 확인하는 Python 테스트 8개가 있습니다. 수집 결과가 0개이거나 기대한 파일·테스트를 찾지 못하면 초록으로 판정하지 말고 경로·파일명·구문 오류를 먼저 해결합니다.
- **초록**: 이 실행 조건에서 예측이 살아남았습니다. 그래도 "왜 맞았는지"를 원문에서 한 문장 찾아 둡니다. 다른 파일 시스템, 도구 버전, 설정에서는 달라질 수 있습니다.
- **값 비교 실패**: 테스트가 정상적으로 컴파일·실행됐는지 먼저 확인한 뒤, expected(내 예측)와 actual(실제)을 가설 노트 "실제" 칸에 옮기고 ✗ 표시합니다.
  컴파일·수집 오류, 명령 실패, 잘못된 작업 디렉터리는 예측 반증이 아니므로 먼저 환경과 타이핑을 바로잡습니다.
  **고치기 전에** "어긋난 곳"과 "고친 모델"을 쓰고, 그다음 테스트 값을 고치되 `# Hn 예측 <내 예측> → 관찰 <실제>`처럼 흔적을 남깁니다.

**H5는 별도의 두 번째 실험입니다.** 첫 실행에서 H1–H4와 H6–H9의 관찰을 가설 노트에 기록한 뒤 `Makefile`의 `clean:` 위에 `.PHONY: clean`을 추가합니다. 변경된 조건에 대해 H5와 H4의 새 예측을 먼저 기록한 다음 테스트의 H4 예측 칸을 새 조건에 맞춰 바꾸고 `make q Q=01`을 다시 실행합니다. 첫 실행의 결과는 노트에 보존하고 덮어쓰지 마세요. H5 자체를 검증하는 전용 테스트 함수는 없으며, H4를 조건 변경 전후로 비교하는 후속 실험입니다.

## 5. 비틀어 보기 (새 가설을 세우고 다시)
- `make -n`, `make -d | head -40`: Make는 무엇을 비교했나?
- `$<`, `$@` 대신 파일 이름을 직접 쓰면? `src/*.txt` 마다 `out/*.TXT`를 만드는 **패턴 규칙** `$(OUT)/%.TXT: src/%.txt`로 바꿔 보기
- Gradle: `tasks.create("hello2") { println("[configure] hello2") }`(즉시 생성)로 바꾸면 H7은? → 원문 "Task Configuration Avoidance"
- `./gradlew -p labs/build/gradle -q help --configuration-cache`를 두 번 실행하면 H6은?
- `uv.lock`과 `pyproject.toml`을 열어 `pytest` 줄을 찾기. Gradle에서 같은 역할을 하는 파일은?
- 루트 `Makefile`을 위에서부터 읽고, `make -n check`가 어떤 순서로 무엇을 부르는지 예측한 뒤 확인

## 완료 조건
- [ ] `make q Q=01` 통과, 빈칸 없음
- [ ] `Q01 가설`: verdict 판정, 틀린 H마다 "고친 모델"
- [ ] 틀린 예측 하나 이상에 대해 원문을 읽은 코넬 노트 (`20-cornell/build/`, 예: `make-4.6-phony`)
- [ ] zettel 1개: 살아남거나 고쳐진 주장. 예: "Gradle의 register 블록은 필요할 때만 실행된다"
- [ ] [[tool-make]], [[tool-gradle]], [[tool-uv]]의 "내 메모"에 한 줄씩

## 회고
