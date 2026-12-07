# 08. 테스트 전략

테스트는 "코드가 의도대로 동작하는지 자동으로 확인하는 코드"입니다. `@Test` 가 붙은 함수 하나가 테스트 하나이고,
`assertEquals(기대값, 실제값)` 이 다르면 실패합니다.

```bash
./gradlew test                                   # 전부 (약 30초, Docker 불필요)
./gradlew test --tests '*RecordingServiceTest'   # 이름이 맞는 테스트만
```

결과 리포트: `build/reports/tests/test/index.html` 을 브라우저로 열면 `@DisplayName` 의 한글 이름으로 보입니다.

## 테스트 4단계

| 단계 | 파일 | 무엇을 | 필요한 것 | 속도 |
|---|---|---|---|---|
| 1. 도메인 | `domain/RecordingTest`, `QualityPolicyTest` | 상태 전이, 품질 규칙 | 없음 (순수 Kotlin) | ms |
| 2. 애플리케이션 | `application/RecordingServiceTest` | 유스케이스 흐름, 멱등성 | 가짜 어댑터 (`Fakes.kt`) | ms |
| 3. 아키텍처 | `architecture/HexagonalArchitectureTest` | 의존성 방향 규칙 | ArchUnit | 1초 |
| 4. 통합(E2E) | `integration/RecordingFlowIntegrationTest` | HTTP → Kafka → DB 전체 | Spring + 내장 Kafka + H2 | 10초 |

아래로 갈수록 느리고 깨지기 쉬우니, **규칙은 1~2단계에서 촘촘하게**, 4단계는 "연결이 잘 됐나"만 확인합니다.

## 1~2단계: 가짜 어댑터의 힘

```kotlin
private val store = InMemoryRecordingStore()        // RecordingStore 포트 구현 (dict 기반)
private val events = RecordingEventCollector()      // RecordingEventPublisher 포트 구현 (list 에 쌓기)
private val service = RecordingService(store, events, QualityPolicy(), fixedClock)
```

Spring 도 안 띄우고 그냥 생성자로 만듭니다. 서비스가 Spring 을 몰라서 가능한 일입니다.
진짜 DB 대신 `Map` 에 저장하고, 진짜 Kafka 대신 `List` 에 쌓는 작은 클래스입니다 (`application/Fakes.kt`).
mock 라이브러리 없이 "이벤트가 몇 개 나갔나"를 그냥 리스트 길이로 확인할 수 있어 읽기 쉽습니다.

## 3단계: ArchUnit

```kotlin
noClasses().that().resideInAPackage("..domain..")
    .should().dependOnClassesThat().resideInAnyPackage("..adapter..", "org.springframework..", ...)
```

"도메인은 Spring 을 import 하면 안 된다" 같은 규칙을 **사람의 기억이 아니라 테스트**로 지킵니다.
일부러 `Recording.kt` 에 `import org.springframework.stereotype.Component` 를 넣고 테스트를 돌려보세요. 빨갛게 됩니다.

## 4단계: `@SpringBootTest` + `@EmbeddedKafka`

```kotlin
@SpringBootTest
@AutoConfigureMockMvc
@EmbeddedKafka(partitions = 3, bootstrapServersProperty = "spring.kafka.bootstrap-servers")
class RecordingFlowIntegrationTest
```

- `@EmbeddedKafka`: 테스트 JVM 안에서 진짜 Kafka 브로커를 띄우고, 그 주소를 `spring.kafka.bootstrap-servers` 에 넣어줍니다.
- DB 는 `src/test/resources/application.yml` 에서 H2 메모리 DB 로 바꿔 둡니다.
- `MockMvc` 는 실제 포트를 열지 않고 HTTP 요청을 흉내 내서 컨트롤러에 바로 전달하는 테스트 도구입니다.
- Kafka 처리는 비동기라 바로 확인하면 아직 `REGISTERED` 입니다. 그래서 **Awaitility** 로 "20초 안에 VALIDATED 가 될 때까지" 기다립니다.

```kotlin
await.atMost(Duration.ofSeconds(20)) untilAsserted {
    assertEquals("VALIDATED", getJson("/api/recordings/$id").get("status").asString())
}
```

`Thread.sleep(3000)` 으로 대충 기다리면 느린 PC 에서 가끔 실패하는 "flaky 테스트"가 됩니다.

## 함정 메모

- **한글 백틱 테스트 이름**: Kotlin 에서는 ``fun `등록하면 REGISTERED`()`` 처럼 쓸 수 있지만,
  OS 로케일이 UTF-8 이 아니면 컴파일이 깨질 수 있습니다. 그래서 영어 함수명 + `@DisplayName("한글")` 로 썼습니다.
- **Spring Boot 4 의 테스트 패키지 이동**: `@AutoConfigureMockMvc` 의 import 가
  `org.springframework.boot.webmvc.test.autoconfigure` 로 바뀌었고, 이를 위해 `spring-boot-starter-webmvc-test` 가 필요합니다.
- **Jackson 3**: `JsonNode.asText()` 대신 `asString()` 을 씁니다 (`tools.jackson.databind.JsonNode`).

## 기억이 흐릿할 때 다시 볼 것

- 규칙 테스트는 도메인/서비스 단위로 (빠르고 안 깨짐).
- 통합 테스트는 "연결" 확인용으로 적게.
- 비동기 결과는 sleep 말고 Awaitility.
