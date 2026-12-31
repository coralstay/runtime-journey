rootProject.name = "runtime-journey"

// JVM 실습은 labs/jvm 에 있다. IntelliJ로 저장소 루트를 열면 이 설정을 읽어 Gradle 프로젝트로 가져온다.
include(":jvm")
project(":jvm").projectDir = file("labs/jvm")
