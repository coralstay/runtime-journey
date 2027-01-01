---
type: tool
tags: [tool, build, c]
---
# CMake

> [[00-START-HERE|Home]] · 설명서: https://cmake.org/cmake/help/latest/ · 퀘스트 [[Q08-build-c-with-cmake|Q08 CMake로 C 빌드하기]]
> CMake는 직접 빌드하지 않고 **빌드 파일(Makefile이나 Ninja)을 만들어 주는** 도구입니다. CLion이 C 프로젝트를 이해하는 기준이기도 합니다.

## 자주 쓰는 명령
| 명령 | 언제 |
|---|---|
| `cmake -S . -B build` | 설정 (빌드 파일 생성) |
| `cmake -S . -B build -DCMAKE_BUILD_TYPE=Debug` | 디버그 빌드 |
| `cmake -S . -B build -DCMAKE_C_COMPILER=/opt/homebrew/opt/llvm/bin/clang` | 컴파일러 고르기 |
| `cmake -S . -B build -DCMAKE_EXPORT_COMPILE_COMMANDS=ON` | `compile_commands.json` 생성 (IDE와 clangd용) |
| `cmake --build build` | 빌드 |
| `cmake --build build --verbose` | 실제 컴파일 명령 보기 |
| `ctest --test-dir build` | 테스트 실행 |

## 내 메모
