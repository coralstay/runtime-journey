---
type: tool
tags: [tool, build, jvm]
---
# Gradle

> [[00-START-HERE|Home]] · 설명서: https://docs.gradle.org/current/userguide/userguide.html · 퀘스트 [[Q01-build-tools-make-gradle-uv|Q01 빌드 도구 Make Gradle uv]], [[Q05-gradle-in-depth|Q05 Gradle 깊게]]
> 이 저장소는 루트 `settings.gradle.kts`가 `labs/jvm`을 `:jvm` 프로젝트로 포함합니다. 항상 wrapper(`./gradlew`)를 씁니다.

## 핵심 개념
| 개념 | 뜻 |
|---|---|
| settings → configuration → execution | 세 단계. 설정 스크립트를 읽고, 태스크 그래프를 만들고, 필요한 태스크만 실행합니다. |
| 태스크(task)와 의존(dependsOn) | `test`는 `compileTestJava`를, 그것은 `compileJava`를 필요로 합니다. |
| 증분 빌드, `UP-TO-DATE` | 입력과 출력이 그대로면 건너뜁니다. Make의 타임스탬프 비교를 내용 기준으로 바꾼 것입니다. |
| wrapper | `gradle/wrapper/gradle-wrapper.properties`에 고정된 버전을 내려받아 씁니다. |

## 자주 쓰는 명령
| 명령 | 언제 |
|---|---|
| `./gradlew tasks --all` | 어떤 태스크가 있나 |
| `./gradlew :jvm:test --tests 'journey.q03.*'` | 테스트 일부만 실행 |
| `./gradlew :jvm:test -m` (`--dry-run`) | 실행할 태스크 순서만 보기 |
| `./gradlew :jvm:dependencies` | 의존성 트리 |
| `./gradlew help --task test` | 태스크 설명과 옵션 |
| `./gradlew build --info` / `--debug` | 자세한 로그 |
| `./gradlew build --continuous` | 파일이 바뀔 때마다 다시 실행 |
| `./gradlew javaToolchains` | Gradle이 찾은 JDK 목록 |
| `./gradlew --stop` | 데몬 종료 (이상하게 굴 때) |

## 내 메모
