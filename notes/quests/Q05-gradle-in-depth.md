---
type: quest
id: Q05
status: planned
runtimes: [build]
---
# Q05 Gradle 깊게

> [[00-START-HERE|Home]] · 전체 카드는 계획 단계입니다. 아래 첫 실험은 현재 저장소의 Gradle 태스크 그래프만 안전하게 살펴봅니다.

## 질문
태스크 그래프, 증분 빌드, 의존성 해결, 테스트 필터는 어떻게 동작하나? Make로 같은 일을 하면 무엇이 어려운가?

## 첫 따라 하기 — Gradle 태스크 그래프

### 실행 전에 생각하기
`compileJava`와 `test`를 요청하면 어떤 선행 태스크가 필요할지 자신의 말로 적습니다. `--dry-run`이 태스크를 실제 실행하는지, 테스트를 수집하는지도 각각 예측합니다.

| 요청 | 실행 전에 적을 것 |
|---|---|
| `:jvm:compileJava` | 예상 태스크와 관계 |
| `:jvm:test` | 추가될 태스크와 관계 |
| 같은 요청을 다시 dry-run | 앞선 실행에서 무엇이 바뀌어야 한다고 생각하는가? |

### 직접 실행하고 기록하기
저장소 루트에서 아래 명령을 차례로 실행하고, 표시된 태스크 이름과 순서를 기록합니다.

```bash
./gradlew --dry-run :jvm:compileJava
./gradlew --dry-run :jvm:test
./gradlew --dry-run :jvm:test
```

실제 태스크 실행과 dry-run 출력을 구별합니다. `--dry-run`만으로는 증분 빌드가 입력 변경을 감지하는지, 테스트가 수집되는지, 의존성을 내려받는지 검증한 것이 아닙니다. 출력이 예상과 달랐다면 task dependency와 task ordering을 구분해 [Gradle 작업 실행 제어](https://docs.gradle.org/current/userguide/controlling_task_execution.html)를 읽습니다.

### 기록하고 비틀기
- 예측·실제 태스크 목록·Gradle 버전을 적고, 태스크 그래프만으로 알 수 없는 점도 한 가지 적습니다.
- `:jvm:compileJava`와 `:jvm:test` 대신 다른 요청을 하나 골라 dry-run 출력을 비교합니다.
- 이 첫 실험은 증분 빌드, 의존성 해결, 테스트 필터를 다루지 않습니다. 그런 주제는 별도 작은 Gradle 프로젝트와 입력·출력 변경 실험이 필요합니다.

## 후속 질문 후보 (계획)
- task A가 B에 의존하면 A만 요청할 때 어떤 순서를 예측할까? [Gradle 작업 실행 제어](https://docs.gradle.org/current/userguide/controlling_task_execution.html)에서 의존성과 순서 지정의 차이를 확인한다.
- 입력 파일을 바꾸지 않은 재실행과 입력만 바꾼 재실행에서 무엇이 달라질까? [증분 빌드](https://docs.gradle.org/current/userguide/incremental_build.html)의 inputs·outputs와 실행 로그를 대조한다.
- 테스트 필터가 일치하는 테스트를 찾지 못하면 실행 결과를 어떻게 해석해야 할까? [테스트 필터링](https://docs.gradle.org/current/userguide/java_testing.html#test_filtering)의 설정과 수집 수를 함께 확인한다.

## 심화 읽을 곳과 도구 (계획)
Gradle User Manual · [[tool-gradle]] · `./gradlew -m`, `--info`, `dependencies`
