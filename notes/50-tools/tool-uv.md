---
type: tool
tags: [tool, build, python]
---
# uv (Python 프로젝트와 패키지 관리)

> [[00-START-HERE|Home]] · 설명서: https://docs.astral.sh/uv/ · 퀘스트 [[Q01-build-tools-make-gradle-uv|Q01 빌드 도구 Make Gradle uv]], [[Q13-packaging-and-deployment|Q13 패키징과 배포]]
> 이 저장소는 루트 `pyproject.toml` 하나로 `labs/cpython`, `labs/llvm`, `labs/build` 테스트를 함께 관리합니다. Python 버전은 `.python-version`(3.14)입니다.

## 핵심 개념
| 개념 | 뜻 |
|---|---|
| `pyproject.toml` | 프로젝트 설정 (의존성, pytest 설정) |
| `uv.lock` | 정확한 버전 고정. Gradle의 잠금 파일, npm의 lock과 같은 역할입니다. |
| `.venv/` | 프로젝트 전용 가상환경. `uv sync`가 만듭니다. |

## 자주 쓰는 명령
| 명령 | 언제 |
|---|---|
| `uv sync` | lock대로 `.venv` 맞추기 |
| `uv run pytest -k q03` | 가상환경 안에서 실행 |
| `uv run python -X importtime -c 'import json'` | 가상환경의 python으로 한 줄 실행 |
| `uv add --dev 패키지` | 개발용 의존성 추가 (pyproject와 lock이 함께 바뀜) |
| `uv tree` | 의존성 트리 |
| `uv python list` / `uv python install 3.14` | 설치된 Python 보기 / 설치 |
| `uv run --with rich python` | 잠깐만 패키지를 얹어 실행 (프로젝트는 그대로) |

## 내 메모
