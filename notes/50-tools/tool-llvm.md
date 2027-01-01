---
type: tool
tags: [tool, compiler, llvm]
---
# LLVM · clang 명령 모음

> [[00-START-HERE|Home]] · clang 사용법: https://clang.llvm.org/docs/UsersManual.html · opt: https://llvm.org/docs/CommandGuide/opt.html · 지도 [[llvm-map]]
> Homebrew LLVM을 씁니다: `/opt/homebrew/opt/llvm/bin/`. Apple 기본 `clang`(`/usr/bin/clang`)은 `opt`, `llc`, `lli`가 없고 버전도 다릅니다. Makefile의 `LLVM_BIN` 변수로 바꿀 수 있습니다.

## C → IR → 기계어
| 명령 | 무엇을 보나 | 실험 카드 |
|---|---|---|
| `clang -S -emit-llvm -O0 -fno-discard-value-names f.c -o f.ll` | 최적화 전 IR (변수 이름 유지) | Q02 |
| `clang -S -emit-llvm -O2 f.c -o f.ll` | 최적화 후 IR | Q02, Q04 |
| `clang -S -O2 f.c -o f.s` | 어셈블리 | Q02 |
| `clang -### f.c` | clang이 실제로 부르는 명령들 | Q08 |
| `clang -Wall -Wextra -Wunsequenced f.c` | 경고 (평가 순서 문제 포함) | Q03 |
| `clang -fsanitize=undefined f.c && ./a.out` | 실행 중 UB 잡기 | Q04 |
| `make ir F=labs/llvm/q02/add.c O=-O2` | 이 저장소의 단축 명령 | Q02 |

## IR 다루기
| 명령 | 무엇을 하나 | 실험 카드 |
|---|---|---|
| `opt -S -passes=mem2reg f.ll` | `alloca`를 SSA 레지스터로 (가장 먼저 해 볼 패스) | Q04 |
| `opt -S -passes='instcombine,simplifycfg' f.ll` | 대표적인 정리 패스 | Q04 |
| `opt -S -O2 f.ll` | `-O2` 파이프라인 전체 | Q09 |
| `opt -print-passes` | 패스 이름 목록 | Q09 |
| `llc f.ll -o f.s` | IR → 어셈블리 | Q02 |
| `lli f.ll` | IR을 바로 실행 (JIT) | Q09 |
| `llvm-as` / `llvm-dis` | 텍스트 IR ↔ 비트코드 | Q02 |
| `FileCheck` | IR 출력 패턴 검사 (LLVM 자체 테스트 도구) | Q03 |

-O0으로 만든 IR에는 `optnone`이 붙어 있어서 `opt`가 아무것도 하지 않습니다. `opt`로 실험하려면 `clang -O0 -Xclang -disable-O0-optnone`으로 만듭니다.

## 내 메모
