---
type: tool
tags: [tool, build]
---
# Make

> [[00-START-HERE|Home]] · 설명서: https://www.gnu.org/software/make/manual/ · 실험 카드 [[Q01-build-tools-make-gradle-uv|Q01 빌드 도구 Make Gradle uv]]
> macOS 기본 make는 **GNU Make 3.81**(2006년판)입니다. 새 기능(`.ONESHELL`, `.RECIPEPREFIX`, `$(file …)`)은 없습니다. 필요하면 `brew install make`로 `gmake`를 씁니다.

## 핵심 개념
| 개념 | 뜻 |
|---|---|
| `대상: 전제` + 탭으로 시작하는 명령 | "대상 파일이 없거나 전제보다 오래됐으면 명령을 실행한다" |
| `.PHONY: x` | x는 파일이 아니므로 항상 실행합니다. |
| `%.ll: %.c` | 패턴 규칙. 이름 규칙으로 만드는 방법을 한 번에 적습니다. |
| `$@` `$<` `$^` | 대상, 첫 전제, 모든 전제 |
| `=` `:=` `?=` | 늦은 확장, 즉시 확장, 비어 있을 때만 대입 |

## 자주 쓰는 명령
| 명령 | 언제 |
|---|---|
| `make` | 기본 대상 실행 (이 저장소에서는 help) |
| `make -n 대상` | 실행하지 않고 **무엇을 할지만** 출력 |
| `make -B 대상` | 최신이어도 무조건 다시 만들기 |
| `make 변수=값` | 변수 덮어쓰기, 예: `make ir O=-O2` |
| `make -C 폴더` | 다른 폴더의 Makefile 실행 |
| `make -p -f /dev/null` | 내장 규칙과 변수 전부 보기 |
| `make -d` | 왜 다시 만드는지(또는 안 만드는지) 추적 |

## 내 메모
<!-- 직접 해 보고 알게 된 것을 적는다 -->
