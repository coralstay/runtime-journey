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
    // 건너뛴 테스트(= 아직 안 한 TODO)도 보이게 한다.
    testLogging {
        events("passed", "skipped", "failed")
    }
}
