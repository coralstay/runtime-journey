---
type: quest
id: Q01
status: todo
runtimes: [build]
---
# Q01 빌드 도구: Make, Gradle, uv

> [[Home]] · 이전 [[Q00 준비와 IDE]] · 다음 [[Q02 같은 덧셈, 세 런타임]]

## 왜
세 런타임이 빌드 도구를 하나씩 씁니다(JVM은 Gradle, Python은 uv, C는 Make와 CMake). 이 도구들은 모두 **"무엇을, 무엇으로부터, 언제 다시 만드나"**라는 같은 문제를 풉니다. 차이를 알면 이후 퀘스트에서 도구가 아니라 내용에 집중할 수 있습니다.

## 읽을 곳
| 도구 | 원문 | 치트시트 |
|---|---|---|
| Make | GNU Make 설명서 2장 "An Introduction to Makefiles" | [[tool-make]] |
| Gradle | User Manual "Build Lifecycle", "Incremental build" | [[tool-gradle]] |
| uv | "Projects" 개념 문서 (pyproject, lock, venv) | [[tool-uv]] |
| 이 저장소 | 루트 `Makefile`을 위에서부터 읽기 | |

## 질문 (코넬 노트 Cue로 옮겨 적기)
1. Make는 "다시 만들어야 하나"를 무엇으로 판단하나? Gradle은?
2. `.PHONY`가 없으면 무슨 일이 생기나?
3. Gradle의 세 단계(초기화, 설정, 실행)에서 `println`을 설정 단계에 쓰면 어떻게 되나?
4. `uv.lock`과 `pyproject.toml`은 각각 무엇을 책임지나? Gradle에서 같은 역할을 하는 것은?
5. 루트 `make check`는 어떤 순서로 무엇을 부르나? (`make -n check`로 확인)

## 실험 (직접 타이핑)
| 파일 | 할 일 |
|---|---|
| `labs/build/make/Makefile` | 주석에 적힌 목표 1~5를 직접 작성 |
| `labs/jvm/build.gradle.kts` | `hello` 태스크 등록 |
| `labs/build/tests/test_q01_build_tools.py` | `pytestmark` 줄을 지우고 테스트 5개 작성 |

관찰:
- `make -n check`, `make -d` (출력이 깁니다. 앞부분만)
- `./gradlew :jvm:test -m`, `./gradlew :jvm:test` 두 번 실행해서 `UP-TO-DATE` 확인
- `uv tree`, `uv run python -c 'import sys; print(sys.prefix)'`

## 완료 조건
- [ ] `make q Q=01` 통과 (건너뜀 0)
- [ ] 노트: 질문 5개에 답한 코넬 노트 1개 (이름 예: `build-q01`)
- [ ] zettel 1개 이상. 예: "Make와 Gradle의 최신 판단 기준 비교"
- [ ] [[tool-make]], [[tool-gradle]], [[tool-uv]]의 "내 메모"에 한 줄씩

## 회고
