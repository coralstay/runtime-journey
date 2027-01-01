---
type: quest
id: Q18
status: todo
runtimes: [cpp, llvm]
---
# Q18 C++ 객체 수명, RAII와 sanitizer

> [[00-START-HERE|시작 안내]] · [[Q04-integer-overflow|Q04 정수 경계]] · [[Q12-concurrency-and-memory-model|Q12 동시성과 메모리 모델]] · [[tool-llvm|Clang·LLVM 도구 안내]]

## 왜

C++에서 메모리 안전성은 allocator만의 주제가 아닙니다. 객체의 lifetime, ownership, RAII(resource acquisition is initialization), 예외 경로와 동시 접근이 함께 작동합니다. AddressSanitizer(ASan), UndefinedBehaviorSanitizer(UBSan), ThreadSanitizer(TSan)는 특정 실행에서 일부 오류를 찾아 주는 도구이지, 프로그램 전체의 안전성 증명기가 아닙니다.

이 카드는 작은 로컬 프로그램만 다룹니다. 의도적으로 잘못된 접근이 있는 코드는 sanitizer 빌드에서만 실행하며, 운영 프로그램이나 외부 입력을 대상으로 하지 않습니다.

## 준비와 읽을 곳

- LLVM 23의 `clang++`를 사용합니다. `LLVM_BIN`이 설정되어 있으면 그 경로를, 아니면 `/opt/homebrew/opt/llvm/bin`을 기준으로 합니다.
- CMake 프로젝트·전역 설정·의존성을 바꾸지 않습니다. 생성한 실행 파일은 개인 작업 복사본의 `labs/cpp/scratch/q18/`에 둡니다.
- [C++ working draft: object lifetime `[basic.life]`](https://eel.is/c++draft/basic.life) · [destructor `[class.dtor]`](https://eel.is/c++draft/class.dtor) · [data races `[intro.races]`](https://eel.is/c++draft/intro.races)
- [Clang AddressSanitizer](https://clang.llvm.org/docs/AddressSanitizer.html) · [UndefinedBehaviorSanitizer](https://clang.llvm.org/docs/UndefinedBehaviorSanitizer.html) · [ThreadSanitizer](https://clang.llvm.org/docs/ThreadSanitizer.html)
- 진단에 더 쓰는 도구: [`clang-tidy`](https://clang.llvm.org/extra/clang-tidy/) 정적 분석, [`clang-format`](https://clang.llvm.org/docs/ClangFormat.html) 형식화, [`lldb`](https://lldb.llvm.org/) 디버깅, [`llvm-symbolizer`](https://llvm.org/docs/CommandGuide/llvm-symbolizer.html) symbol 해석, CMake/CTest 빌드·테스트 실행. 이 목록의 설치·IDE 통합은 카드에서 검증하지 않습니다.

## 예측 먼저

저장소 밖의 개인 비공개 보관함에 `Q18 가설`을 만들고, 각 파일을 입력하기 전에 현재 질문의 예측과 근거를 기록합니다.

| 항목 | 묻는 것 | 내 예측 / 근거 |
|---|---|---|
| C++ 1 | 중괄호 scope를 벗어날 때 자동 객체와 `std::unique_ptr`가 관리하는 객체의 lifetime은 어떤 순서로 끝날까? | |
| C++ 2 | 소유 포인터를 reset한 뒤 이전 raw pointer를 역참조하면 C++ 표준은 어떤 동작을 보장할까? ASan은 이 한 실행에서 무엇을 관찰할 수 있을까? | |
| C++ 3 | signed `int`의 최댓값을 넘기는 연산은 정의된 wraparound인가? UBSan이 진단하지 않은 실행은 어떤 주장까지 뒷받침할까? | |
| C++ 4 | 두 스레드가 동기화 없이 같은 non-atomic 객체를 수정하면 C++ memory model에서 어떤 조건이 성립할까? TSan이 실행하지 않은 경로까지 검사할 수 있을까? | |

## 실험 A — scope, destructor와 RAII

`raii.cpp`를 입력합니다. 이 파일은 수명과 scope 종료 순서를 관찰하며 의도적 UB를 포함하지 않습니다.

```cpp
#include <iostream>
#include <memory>
#include <string>
#include <utility>

struct Resource {
  explicit Resource(std::string name) : name(std::move(name)) {}
  ~Resource() { std::cout << "destroy " << name << '\n'; }
  std::string name;
};

int main() {
  Resource outer{"outer"};
  {
    Resource inner{"inner"};
    auto owned = std::make_unique<Resource>("owned");
    std::cout << "inside\n";
  }
  std::cout << "after inner scope\n";
}
```

먼저 생성·scope 종료·destructor 출력 순서를 예측합니다. `Resource`의 직접 소유, `unique_ptr`의 소유, `owned` 변수의 수명을 그림으로 표시하고 다음 명령을 실행합니다.

```bash
mkdir -p labs/cpp/scratch/q18
CXX="${LLVM_BIN:-/opt/homebrew/opt/llvm/bin}/clang++"
"$CXX" -std=c++20 -Wall -Wextra -Wpedantic -g labs/cpp/scratch/q18/raii.cpp -o labs/cpp/scratch/q18/raii
labs/cpp/scratch/q18/raii
```

같은 터미널 session에서 다음 실험 명령도 실행합니다. 터미널을 새로 열었다면 `CXX` 변수를 다시 지정합니다.

## 실험 B — ASan과 객체 수명 오류

`asan-lifetime.cpp`를 직접 입력하기 전에 raw pointer가 소유권을 갖는지, `reset()` 뒤에 객체가 살아 있는지 예측합니다. 이 코드는 일부러 수명이 끝난 객체에 접근합니다. **일반 빌드로 실행하지 말고 아래 ASan 빌드로만 실행**합니다.

```cpp
#include <iostream>
#include <memory>

int main() {
  auto owner = std::make_unique<int>(17);
  int* borrowed = owner.get();
  owner.reset();
  std::cout << *borrowed << '\n';
}
```

```bash
"$CXX" -std=c++20 -O1 -g -fsanitize=address -fno-omit-frame-pointer \
  labs/cpp/scratch/q18/asan-lifetime.cpp -o labs/cpp/scratch/q18/asan-lifetime
ASAN_OPTIONS=detect_leaks=0 labs/cpp/scratch/q18/asan-lifetime
```

실행 전 예상 진단과 종료 상태를 적고, 실제 진단의 source location·접근 종류·allocation/free stack을 읽습니다. 보고서가 없더라도 수명 오류가 정의된 동작으로 바뀌지는 않습니다.

## 실험 C — UBSan과 언어 규칙 위반

`ubsan-overflow.cpp`를 입력하기 전에 signed integer overflow에 대한 C++ 규칙과 도구가 탐지하는 범위를 확인합니다. 코드는 sanitizer 빌드로만 실행합니다.

```cpp
#include <iostream>
#include <limits>

int main(int argc, char**) {
  volatile int left = std::numeric_limits<int>::max();
  volatile int right = argc;
  int sum = left + right;
  std::cout << sum << '\n';
}
```

```bash
"$CXX" -std=c++20 -O1 -g -fsanitize=undefined -fno-sanitize-recover=all \
  labs/cpp/scratch/q18/ubsan-overflow.cpp -o labs/cpp/scratch/q18/ubsan-overflow
labs/cpp/scratch/q18/ubsan-overflow
```

컴파일 실패와 sanitizer의 런타임 진단을 구분합니다. 실행이 조용히 끝났더라도 최적화·입력·instrumentation 범위가 남으므로 UB가 안전하다는 증거로 판정하지 않습니다.

## 실험 D — TSan과 data race

`tsan-race.cpp`는 두 thread가 동기화 없이 같은 non-atomic 변수를 증가시킵니다. 실행 전에 race의 정의와 TSan의 진단 가설을 적습니다. TSan 지원이 확인된 환경에서만 이 별도 실행 파일을 사용합니다.

```cpp
#include <iostream>
#include <thread>

int main() {
  int shared = 0;
  auto increment = [&shared] {
    for (int i = 0; i < 100'000; ++i) {
      ++shared;
    }
  };
  std::thread first(increment);
  std::thread second(increment);
  first.join();
  second.join();
  std::cout << shared << '\n';
}
```

```bash
"$CXX" -std=c++20 -O1 -g -fsanitize=thread \
  labs/cpp/scratch/q18/tsan-race.cpp -o labs/cpp/scratch/q18/tsan-race
labs/cpp/scratch/q18/tsan-race
```

컴파일러가 TSan runtime을 찾지 못하거나 실행 환경이 지원되지 않으면 프로그램의 결과로 해석하지 말고 빌드·환경 오류로 기록합니다. TSan이 이 입력 실행에서 보고하지 않더라도 race-free를 증명하지 않습니다. 같은 문제를 `std::atomic<int>` 또는 mutex로 고친 별도 코드를 만들고 의미 규칙과 진단을 비교합니다.

## 진단 결과를 실무 판단으로 연결하기

| 도구 | 이 카드에서 맡기는 질문 | 결과의 한계 |
|---|---|---|
| ASan | 실행한 경로에서 일부 out-of-bounds/use-after-free 등을 찾았는가? | 미실행 경로·instrumentation 밖의 오류를 보장하지 않음 |
| UBSan | 선택한 instrumentation이 실행 중 어떤 언어 규칙 위반을 진단했는가? | 가능한 UB 전체나 모든 표준 위반을 검증하지 않음 |
| TSan | 실행 중 관찰한 thread 간 race 후보가 있는가? | 미실행 scheduling·경로에서 race가 없다는 증명이 아님 |
| `clang-tidy` / `lldb` | 정적 규칙 또는 특정 실행의 상태를 보완 조사할 수 있는가? | 각 도구의 검사 규칙·실행 coverage·설정에 좌우됨 |

프로덕션 업무에서는 재현 입력, compiler/version/flags, 최소화된 로그와 stack trace, 수정 후 회귀 테스트를 함께 보관합니다. Sanitizer 빌드는 성능·메모리 사용량이 달라질 수 있으므로 성능 benchmark 결과로 대체하지 않습니다.

## 완료 조건

- [ ] 자동 객체·RAII 소유자·borrowed pointer의 수명 관계를 설명함
- [ ] ASan·UBSan·TSan을 각기 독립된 빌드로 실행하거나 지원 불가 환경을 구분함
- [ ] 표준이 정의하는 문제와 도구가 탐지한 관찰을 서로 다른 문장으로 기록함
- [ ] 원문과 대조한 뒤 한 변형 조건을 새로 예측함