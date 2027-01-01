---
type: quest
id: Q07
status: planned
runtimes: [jvm, cpython, llvm]
---
# Q07 클래스 로딩과 import

> [[00-START-HERE|Home]] · 전체 카드는 계획 단계입니다. 아래 실험은 JVM class initialization, Python import cache, macOS의 동적 라이브러리 목록 중 일부만 관찰합니다.

## 질문
코드가 처음 쓰일 때 무엇이 일어나나? JVM의 로딩, 링킹, 초기화와 Python의 import, C의 정적·동적 링크를 비교한다.

## 첫 따라 하기 — 첫 사용과 반복 import

### 실행 전에 생각하기
Java의 클래스 초기화와 class loading을 같은 사건으로 취급해도 되는지, Python이 같은 모듈을 두 번 import하면 모듈 본문이 몇 번 평가될지 예측합니다. C 라이브러리 목록은 링크 시점과 실행 시점 중 무엇을 보여 줄 수 있는지도 적습니다.

### 직접 입력하고 관찰하기
먼저 `mkdir -p labs/jvm/scratch/q07`를 실행한 뒤 `labs/jvm/scratch/q07/LoadProbe.java`에 다음 코드를 직접 입력합니다.

```java
package journey.q07;

public class LoadProbe {
  static { System.out.println("class initializer"); }

  public static void main(String[] args) {
    System.out.println("main body");
  }
}
```

컴파일, 실행, 바이트코드 관찰을 각각 수행하고 화면에 나타난 순서를 기록합니다.

```bash
mkdir -p labs/jvm/scratch/q07/classes
javac -d labs/jvm/scratch/q07/classes labs/jvm/scratch/q07/LoadProbe.java
java -cp labs/jvm/scratch/q07/classes journey.q07.LoadProbe
javap -classpath labs/jvm/scratch/q07/classes -c -p journey.q07.LoadProbe
```

Python에서는 먼저 `mkdir -p labs/cpython/scratch/q07`을 실행합니다. `labs/cpython/scratch/q07/event_probe.py`에 `print("module body")` 한 줄을 직접 적고, 한 프로세스에서 반복 import합니다.

```bash
PYTHONPATH=labs/cpython/scratch/q07 .venv/bin/python -c 'import event_probe; import event_probe'
```

macOS에서는 시스템 실행 파일 하나의 의존성 목록을 살펴볼 수 있습니다.

```bash
otool -L /usr/bin/true
```

각각 관찰된 사실과 그 관찰만으로는 말할 수 없는 것을 기록합니다. `otool -L`은 해당 파일의 로드 명령 정보를 보여 주며, 실제 실행 중 라이브러리 로드 순서나 모든 런타임 상태를 증명하지 않습니다.

### 기록하고 비틀기
- Java 실행의 출력 순서와 `javap` 산출물에서 초기화 관련 부분을 찾아 연결합니다. 읽을 곳은 JLS §12.4와 JVMS 5장입니다.
- Python에서 import 대상 이름이나 프로세스를 바꾸면 무엇이 달라질지 하나만 골라 예측하고 실행합니다.
- class loader 위임, 모듈 재로딩, 정적 링크, 플랫폼별 동적 loader의 전체 규칙은 이 첫 실험의 범위가 아닙니다.

## 후속 질문 후보 (계획)
- Java 클래스의 로딩과 초기화는 같은 사건일까? 처음 사용하는 방식 하나를 바꿔 초기화 표식과 로딩 로그를 각각 예측한다. [JLS §12.4](https://docs.oracle.com/javase/specs/jls/se25/html/jls-12.html#jls-12.4)를 확인한다.
- Python에서 같은 모듈을 두 번 import할 때 모듈 본문의 표식은 어떻게 보일까? [Python import system §5.3](https://docs.python.org/3.14/reference/import.html#searching)의 모듈 캐시를 확인한다.
- C 실행 파일의 동적 라이브러리 목록을 보면 빌드 시점과 실행 시점 중 무엇을 알 수 있을까? 플랫폼을 기록하고 로컬 `man otool`과 [Apple의 동적 라이브러리 설명](https://developer.apple.com/library/archive/documentation/DeveloperTools/Conceptual/DynamicLibraries/100-Articles/DynamicLibraryUsageGuidelines.html)을 대조한다.

## 심화 읽을 곳과 도구 (계획)
JLS 12장, JVMS 5장 · PyRef 5장 · `-Xlog:class+load`, `-X importtime`, `otool -L`
