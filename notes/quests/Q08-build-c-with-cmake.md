---
type: quest
id: Q08
status: planned
runtimes: [llvm, build]
---
# Q08 CMake로 C 빌드하기

> [[00-START-HERE|Home]] · 전체 카드는 계획 단계입니다. 아래 첫 실험은 기존 `labs/llvm` 구성을 바꾸지 않고 별도 CMake scratch project를 만듭니다.

## 질문
labs/llvm을 CMake 프로젝트로 바꾸고 CLion으로 연다. Make를 직접 쓸 때와 무엇이 달라지나?

## 첫 따라 하기 — configure와 build의 산출물

### 실행 전에 생각하기
configure와 build가 각각 무엇을 읽고 어떤 파일을 만들 것인지, `compile_commands.json`과 실행 파일이 같은 정보를 담는지 적습니다. 실행 전에 각 파일이 생기거나 생기지 않을 이유를 예측합니다.

### 직접 입력하고 관찰하기
먼저 `mkdir -p labs/llvm/scratch/q08`를 실행한 뒤 `CMakeLists.txt`를 직접 만듭니다.

```cmake
cmake_minimum_required(VERSION 3.20)
project(q08_first LANGUAGES C)
add_executable(q08 main.c)
```

같은 디렉터리에 `main.c`를 만듭니다.

```c
int main(void) {
    return 0;
}
```

저장소 루트에서 configure와 build를 별도로 실행합니다.

```bash
cmake -S labs/llvm/scratch/q08 -B labs/llvm/scratch/q08/build \
  -DCMAKE_EXPORT_COMPILE_COMMANDS=ON
cmake --build labs/llvm/scratch/q08/build
```

각 명령 뒤에 생성된 파일을 직접 확인하고, `compile_commands.json`에서 어떤 컴파일 명령을 기록하는지 적습니다. 선택한 generator와 플랫폼도 함께 기록합니다.

### 기록하고 비틀기
- `main.c`에 출력문 하나를 더한 뒤 build를 다시 실행하기 전에 어떤 작업을 예상하는지 씁니다. build log와 실제 파일 timestamp를 확인합니다.
- 다음에는 `main.c`를 건드리지 않고 `CMakeLists.txt`만 바꿔 차이를 관찰합니다.
- generator, dependency tracking, CLion의 프로젝트 모델은 별도 실험입니다. 이 작은 프로젝트로 기존 `labs/llvm`을 전환하지 않습니다.

## 후속 질문 후보 (계획)
- configure 단계와 build 단계는 각각 어떤 입력을 읽고 산출물을 만들까? [CMake 사용자 상호작용 안내](https://cmake.org/cmake/help/latest/guide/user-interaction/index.html)를 참고한다.
- 헤더 파일만 수정하면 어떤 대상이 다시 컴파일될까? 별도 실험 프로젝트에서 빌드 로그를 관찰하고 [CMake 빌드 시스템 매뉴얼](https://cmake.org/cmake/help/latest/manual/cmake-buildsystem.7.html)과 대조한다.
- `compile_commands.json`과 실제 실행 파일은 서로 무엇을 기록할까? [CMAKE_EXPORT_COMPILE_COMMANDS](https://cmake.org/cmake/help/latest/variable/CMAKE_EXPORT_COMPILE_COMMANDS.html)에서 지원 generator를 확인한다.

## 심화 읽을 곳과 도구 (계획)
[[tool-cmake]] · `compile_commands.json` · CLion
