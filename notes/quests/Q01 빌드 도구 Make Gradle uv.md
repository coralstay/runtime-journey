---
type: quest
id: Q01
status: todo
runtimes: [build]
---
# Q01 빌드 도구: Make, Gradle, uv

> [[Home]] · 이전 [[Q00 준비와 IDE]] · 다음 [[Q02 같은 덧셈, 세 런타임]]

## 왜
세 런타임이 빌드 도구를 하나씩 씁니다(JVM은 Gradle, Python은 uv, C는 Make와 CMake). 모두 **"무엇을, 무엇으로부터, 언제 다시 만드나"**라는 같은 문제를 풉니다.
내 머릿속 "빌드 도구는 이렇게 판단한다"는 모델이 맞는지 테스트로 확인합니다.

## 읽을 곳 (틀린 예측이 나오면)
| 도구 | 원문 | 치트시트 |
|---|---|---|
| Make | GNU Make 설명서 2장 "An Introduction to Makefiles", 4.6 "Phony Targets" | [[tool-make]] |
| Gradle | User Manual "Build Lifecycle", "Lazy configuration" (Task Configuration Avoidance) | [[tool-gradle]] |
| uv | "Projects" 개념 문서 (pyproject, lock, venv) | [[tool-uv]] |

## 0. 타이핑 전에
1. `10-hypothesis/`에 `Q01 가설` 노트를 hypothesis 템플릿으로 만듭니다. `quest: "[[Q01 빌드 도구 Make Gradle uv]]"`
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

## 1. 따라 치기: Make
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

파일: `labs/build/tests/test_q01_build_tools.py`
```python
"""Q01 빌드 도구. 빈칸 자리에 내 예측을 쓴다. 빨강 = 내 모델이 틀린 곳."""

import os
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
MAKE_DIR = ROOT / "labs/build/make"
GRADLE_DIR = ROOT / "labs/build/gradle"
OUT = MAKE_DIR / "out/GREETING.txt"


def run(*cmd, cwd=MAKE_DIR):
    return subprocess.run(cmd, cwd=cwd, capture_output=True, text=True)


def gradle(*args):
    return run(str(ROOT / "gradlew"), "-p", str(GRADLE_DIR), "-q", "--console=plain", *args, cwd=ROOT)


def setup_function():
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
    later = OUT.stat().st_mtime + 5
    os.utime(MAKE_DIR / "src/greeting.txt", (later, later))  # 원본을 결과물보다 5초 뒤로
    assert ("tr a-z A-Z" in run("make").stdout) == ___  # H3


def test_q01_h4_file_named_clean():
    run("make")
    marker = MAKE_DIR / "clean"
    marker.touch()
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
```bash
make q Q=01
```
- **초록**: 모델이 살아남았습니다. 그래도 "왜 맞았는지"를 원문에서 한 문장 찾아 둡니다. 우연히 맞았을 수 있습니다.
- **빨강**: 테스트 출력의 expected(내 예측)와 actual(실제)을 가설 노트 "실제" 칸에 옮기고 ✗ 표시합니다.
  **고치기 전에** "어긋난 곳"과 "고친 모델"을 쓰고, 그다음 테스트 값을 고치되 `# H4 예측 True → 실제 False`처럼 흔적을 남깁니다.

**H5**: `Makefile`의 `clean:` 위에 `.PHONY: clean`을 넣습니다. 테스트를 돌리기 **전에** H5를 예측하고, 돌린 뒤 판정합니다. H4의 기대값을 어떻게 바꿔야 하는지도 적습니다.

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
