// Gradle 빌드 스크립트: "이 프로젝트가 어떤 라이브러리를 쓰고, 어떻게 빌드하는지" 적어두는 파일.
// (Node 의 package.json 과 같은 역할. ./gradlew 를 실행하면 여기 적힌 라이브러리를 자동으로 내려받는다.)
plugins {
    kotlin("jvm") version "2.4.21"
    // Spring 은 클래스를 상속(프록시)해서 기능을 붙이는데, Kotlin 클래스는 기본이 final 이라
    // @Service, @RestController 등이 붙은 클래스를 자동으로 open 으로 만들어 준다.
    kotlin("plugin.spring") version "2.4.21"
    // JPA 엔티티(@Entity)에 필요한 "인자 없는 생성자"를 자동으로 만들어 준다.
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
    // 웹: HTTP 요청을 받아서 JSON 으로 응답하는 기능
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    // 입력 검증: @NotBlank, @Min 같은 규칙
    implementation("org.springframework.boot:spring-boot-starter-validation")
    // DB: 객체를 테이블에 저장/조회 (SQL 을 직접 안 써도 됨)
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    // H2: 설치가 필요 없는 "메모리 안의 DB". 앱을 끄면 데이터도 사라진다 (학습용).
    runtimeOnly("com.h2database:h2")
    // 브라우저에서 H2 DB 안을 볼 수 있는 화면 (http://localhost:8080/h2-console)
    implementation("org.springframework.boot:spring-boot-h2console")
    // Kotlin 지원
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("tools.jackson.module:jackson-module-kotlin")

    // 테스트: ./gradlew test 로 실행되는 자동 검사 코드용
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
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
