---
type: tool
tags: [tool, runtime, jvm]
---
# JVM 명령 모음 (JDK 25)

> [[00-START-HERE|Home]] · JDK 도구 설명서: https://docs.oracle.com/en/java/javase/25/docs/specs/man/index.html · 지도 [[jls-map|JLS-map]], [[jvms-map|JVMS-map]]

## 컴파일과 바이트코드
| 명령 | 무엇을 보나 | 퀘스트 |
|---|---|---|
| `javac -d out Foo.java` | 컴파일 | Q02 |
| `java Foo.java` | 소스 파일을 바로 실행 (컴파일 생략) | Q02 |
| `javap -c -p Foo` | 메서드 바이트코드 | Q02, Q03 |
| `javap -v Foo` | 상수 풀, 속성, 스택 크기까지 전부 | Q02 |
| `jshell` | 한 줄씩 실험 (`/help`, `/vars`) | 모두 |
| `make javap C=journey.q02.Add` | 이 저장소의 단축 명령 | Q02 |

## 실행 관찰 (`java`의 옵션)
| 옵션 | 무엇을 보나 | 퀘스트 |
|---|---|---|
| `-Xlog:class+load` | 어떤 클래스가 언제 올라오나 | Q07 |
| `-Xlog:class+init` | 클래스 초기화 | Q07 |
| `-Xlog:gc` / `-Xlog:gc*` | GC 요약 / 자세히 | Q10 |
| `-XX:+PrintCompilation` | JIT가 컴파일한 메서드 | Q09 |
| `-XX:+UnlockDiagnosticVMOptions -XX:+PrintInlining` | 인라인 결정 | Q09 |
| `-Xint` / `-XX:TieredStopAtLevel=1` | 인터프리터만 / HotSpot C1 컴파일 계층까지만 (JIT 비교) | Q09 |
| `-XX:+PrintFlagsFinal -version` | 모든 VM 플래그의 실제 값 | Q09, Q10 |
| `-XshowSettings:all -version` | 설정, 시스템 속성, 로케일 | Q00 |
| `-XX:StartFlightRecording=duration=30s,filename=rec.jfr` | JFR 기록 시작 | Q10 |

HotSpot의 `C1`과 `C2`는 JIT 컴파일러 계층 이름입니다. 여기서 `C`는 C 언어 실험 항목을 가리키지 않습니다.

## 실행 중인 JVM 보기
| 명령 | 무엇을 보나 | 퀘스트 |
|---|---|---|
| `jcmd` | 실행 중인 JVM 목록 (pid) | Q10 |
| `jcmd <pid> help` | 가능한 진단 명령 | Q10 |
| `jcmd <pid> VM.flags` / `VM.system_properties` | 플래그 / 속성 | Q10 |
| `jcmd <pid> Thread.print` | 스레드 덤프 | Q12 |
| `jcmd <pid> GC.heap_info` | 힙 요약 | Q10 |
| `jstat -gcutil <pid> 1000` | GC 통계를 1초마다 | Q10 |
| `jfr summary rec.jfr` / `jfr print --events jdk.GarbageCollection rec.jfr` | JFR 파일 읽기 | Q10 |

## 모듈과 배포
| 명령 | 무엇을 보나 | 퀘스트 |
|---|---|---|
| `jdeps --summary app.jar` | 어떤 모듈에 의존하나 | Q13 |
| `jlink --add-modules java.base --output rt` | 필요한 모듈만 담은 런타임 | Q13 |

## 내 메모
