plugins {
    java
}

group = "journey"
version = "0.1.0"

repositories {
    mavenCentral()
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    // 빨간 테스트에서 "expected(내 예측) but was(실제)"가 바로 보이게 한다. make 는 -q 로 부르므로 quiet 쪽도 같게.
    testLogging {
        events("passed", "skipped", "failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showStackTraces = false
        quiet {
            events("passed", "skipped", "failed")
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            showStackTraces = false
        }
    }
    // 아직 아무 퀘스트도 타이핑하지 않았거나, make q Q=05처럼 아직 없는 퀘스트를 골라도 실패로 치지 않는다.
    failOnNoDiscoveredTests = false
    filter { isFailOnNoMatchingTests = false }
}
