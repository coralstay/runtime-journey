---
type: quest
id: Q13
status: planned
runtimes: [jvm, cpython, build]
---
# Q13 패키징과 배포

> [[00-START-HERE|Home]] · 전체 카드는 계획 단계입니다. 아래 첫 실험은 Java JAR의 파일 목록을 확인하며, 이식 가능한 배포를 완성하지 않습니다.

## 질문
만든 것을 남에게 주려면? jlink 런타임, wheel, 정적 바이너리.

## 첫 따라 하기 — Java JAR의 포함 범위

### 실행 전에 생각하기
JAR이 실행 파일인지, class 파일 외에 어떤 자원이 포함될 수 있는지 예측합니다. 프로젝트의 JAR 하나를 만들었을 때 JVM이나 애플리케이션 의존성까지 함께 담긴다고 단정할 수 있는지도 적습니다.

### 직접 실행하고 관찰하기
저장소 루트에서 JAR task를 실행하고, archive 안의 항목을 직접 살펴봅니다.

```bash
./gradlew :jvm:jar
jar --list --file labs/jvm/build/libs/jvm-0.1.0.jar
```

파일 목록에서 class, resource, manifest를 분류하고, 실행에 필요한 외부 모듈·라이브러리 중 무엇이 목록에 없는지 기록합니다. 실제 파일명이나 결과가 예상과 다르면 Gradle의 archive 출력과 로컬 JDK 버전을 함께 확인합니다.

### 기록하고 비틀기
- `jar`의 포함 목록과 `jlink`가 만드는 runtime image는 어떤 문제를 각각 해결하는지 [Java `jlink`](https://docs.oracle.com/en/java/javase/25/docs/specs/man/jlink.html)를 읽고 비교합니다.
- 후속 실험에서는 Python wheel의 호환 태그와 C 실행 파일의 동적 의존성을 별도로 관찰합니다.
- 이 실험은 패키지 설치, 다른 머신에서의 실행, 플랫폼 호환성, 서명·재현 가능한 배포를 검증하지 않습니다.

## 후속 질문 후보 (계획)
- Java 애플리케이션의 JAR과 `jlink`로 만든 런타임 이미지는 각각 무엇을 포함할까? [Java `jlink` 문서](https://docs.oracle.com/en/java/javase/25/docs/specs/man/jlink.html)를 확인한다.
- Python wheel 파일 하나가 모든 운영체제와 Python 버전에 설치될까? [Python packaging의 플랫폼 호환 태그](https://packaging.python.org/en/latest/specifications/platform-compatibility-tags/)를 읽고 파일 이름을 관찰한다.
- 실행 파일만 다른 환경에 복사했을 때 동적 라이브러리나 시스템 의존성은 어떻게 확인할까? 로컬 `man otool`과 [Apple의 동적 라이브러리 설명](https://developer.apple.com/library/archive/documentation/DeveloperTools/Conceptual/DynamicLibraries/100-Articles/DynamicLibraryUsageGuidelines.html)을 참고하고 대상 플랫폼을 함께 기록한다.

## 심화 읽을 곳과 도구 (계획)
`jdeps`, `jlink` · `uv build` · [[tool-uv]]

배포 버전 전환·검증·롤백은 [[Q25-deployment-and-rollback|Q25]]에서, schema 변경과 앱 호환성은 [[Q26-database-migration|Q26]]에서 작은 실험으로 이어갑니다.
