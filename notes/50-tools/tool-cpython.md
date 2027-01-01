---
type: tool
tags: [tool, runtime, python]
---
# CPython 명령 모음 (3.14)

> [[00-START-HERE|Home]] · 명령행 옵션: https://docs.python.org/3.14/using/cmdline.html · 지도 [[pyref-map|PyRef-map]], [[cpython-map]]
> 이 저장소에서는 `uv run python …`으로 실행하면 `.venv`의 3.14가 쓰입니다.

## 컴파일 단계 보기
| 명령 | 무엇을 보나 | 퀘스트 |
|---|---|---|
| `python -m tokenize f.py` | 토큰 | Q02 |
| `python -m ast f.py` | AST | Q02, Q03 |
| `python -m dis f.py` | 바이트코드 | Q02, Q03 |
| `dis.dis(f, adaptive=True)` (몇 번 호출한 뒤) | 특수화된 명령 | Q06, Q09 |
| `python -m py_compile f.py` | `.pyc` 만들기 (`__pycache__/`) | Q02 |

## 실행 관찰
| 명령 | 무엇을 보나 | 퀘스트 |
|---|---|---|
| `python -X importtime -c 'import json'` | import마다 걸린 시간 | Q07 |
| `python -X dev f.py` | 개발 모드 (경고와 디버그 검사 켜기) | Q00 |
| `python -m cProfile -s cumtime f.py` | 함수별 실행 시간 | Q06 |
| `python -m timeit 'a + b'` | 짧은 코드의 시간 측정 | Q06 |
| `python -m trace --trace f.py` | 실행되는 줄 추적 | Q03 |
| `python -m pdb f.py` | 디버거 | 모두 |
| `sys.getrefcount(x)`, `gc.get_count()` | 참조 수, GC 세대 | Q10 |
| `sys.monitoring` (PEP 669) | 실행 이벤트 훅 | Q09 |

## 내 메모
