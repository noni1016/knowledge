// Gradle 빌드 스크립트 (Python으로 치면 pyproject.toml + requirements.txt 역할)
plugins {
    kotlin("jvm") version "2.4.21"
    // Spring은 클래스를 상속(프록시)해서 기능을 붙이는데, Kotlin 클래스는 기본이 final이라
    // @Component, @Configuration 등이 붙은 클래스를 자동으로 open 으로 만들어 준다.
    kotlin("plugin.spring") version "2.4.21"
    // JPA 엔티티에 필요한 "인자 없는 생성자"를 자동 생성해 준다.
    kotlin("plugin.jpa") version "2.4.21"
    id("org.springframework.boot") version "4.2.0"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "com.example"
version = "0.0.1-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    // --- 웹 (FastAPI의 라우터 역할) ---
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    // --- DB (SQLAlchemy 역할) ---
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    runtimeOnly("org.postgresql:postgresql")
    // --- Kafka ---
    implementation("org.springframework.boot:spring-boot-starter-kafka")
    // --- 상태 확인용 /actuator/health ---
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    // --- Kotlin 지원 ---
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("tools.jackson.module:jackson-module-kotlin")

    // --- 테스트 (pytest 역할) ---
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-starter-kafka-test")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testImplementation("com.tngtech.archunit:archunit-junit5:1.5.1")
    testImplementation("org.awaitility:awaitility-kotlin")
    testRuntimeOnly("com.h2database:h2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

kotlin {
    compilerOptions {
        // Java 라이브러리의 @Nullable 정보를 Kotlin 타입(String?)에 엄격하게 반영
        freeCompilerArgs.addAll("-Xjsr305=strict", "-Xannotation-default-target=param-property")
    }
}

tasks.withType<Test> {
    useJUnitPlatform()
    testLogging {
        events("passed", "skipped", "failed")
    }
}
