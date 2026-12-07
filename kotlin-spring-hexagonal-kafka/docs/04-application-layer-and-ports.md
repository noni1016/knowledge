# 04. 애플리케이션 계층과 포트 (`application/`)

## 1. 인바운드 포트 = 유스케이스

```kotlin
interface RegisterRecordingUseCase {
    fun register(command: RegisterRecordingCommand): Recording
}
interface ValidateRecordingUseCase { fun validate(recordingId: RecordingId): Recording }
interface GetRecordingQuery { fun get(...); fun list(...) }
```

- 기능 하나당 인터페이스 하나. 파일 목록만 봐도 "이 앱이 무슨 일을 하는지" 보입니다.
- 컨트롤러는 `RegisterRecordingUseCase` 만, Kafka 리스너는 `ValidateRecordingUseCase` 만 의존합니다.
  필요한 것만 알게 하는 것(인터페이스 분리 원칙)입니다.
- 입력은 `RegisterRecordingCommand`. 웹 요청 DTO(`RegisterRecordingRequest`) 를 그대로 받지 않습니다.
  나중에 같은 유스케이스를 Kafka 나 CLI 에서 부를 때 HTTP 모양에 묶이지 않기 위해서입니다.

## 2. 아웃바운드 포트

```kotlin
interface RecordingStore { fun save(...); fun findById(...); fun findAll(...) }
interface RecordingEventPublisher { fun publish(event: RecordingEvent) }
```

서비스가 "필요한 기능"을 **자기 언어로** 정의합니다. `JpaRepository` 의 수십 개 메서드가 아니라
딱 필요한 3개만 있습니다. 이 포트를 구현하는 건 어댑터의 몫입니다.

## 3. `RecordingService`: 순서만 조율한다

```kotlin
override fun validate(recordingId: RecordingId): Recording {
    val recording = recordingStore.findById(recordingId) ?: throw RecordingNotFoundException(recordingId)
    if (recording.status != RecordingStatus.REGISTERED) return recording   // 멱등성

    when (val result = qualityPolicy.evaluate(recording)) {               // 판단은 도메인에게
        QualityResult.Passed -> recording.markValidated()
        is QualityResult.Failed -> recording.reject(result.reasons)
    }
    val saved = recordingStore.save(recording)                             // 저장은 포트에게
    eventPublisher.publish(RecordingValidated(...))                        // 발행도 포트에게
    return saved
}
```

서비스에는 `if (durationSeconds < 10)` 같은 비즈니스 판단이 없습니다. 그건 도메인 몫입니다.
서비스는 "가져오고 → 시키고 → 저장하고 → 알린다"는 **흐름**만 압니다.

### 멱등성(idempotency) 이 왜 필요한가

Kafka 는 기본적으로 **최소 한 번(at-least-once)** 전달합니다. 컨슈머가 처리를 끝내고 오프셋을 커밋하기 직전에
죽으면, 재시작 후 같은 메시지를 다시 받습니다. 그래서 "같은 메시지를 두 번 처리해도 결과가 같게" 만들어야 합니다.
여기서는 "이미 REGISTERED 가 아니면 아무것도 안 함" 으로 해결했고, `RecordingServiceTest.validateIsIdempotent` 가 검증합니다.

## 4. 왜 서비스에 `@Service` 를 안 붙였나

보통 Spring 예제는 `@Service class RecordingService` 로 씁니다. 이 프로젝트는 일부러 빼고
`config/ApplicationConfig.kt` 에서 `@Bean` 으로 등록합니다.

```kotlin
@Bean
fun recordingService(store: RecordingStore, publisher: RecordingEventPublisher, policy: QualityPolicy, clock: Clock) =
    RecordingService(store, publisher, policy, clock)
```

- application 계층이 Spring 을 import 하지 않게 됩니다 (ArchUnit 이 이걸 검사함).
- "무엇을 무엇에 연결했는지"가 한 파일에 모여서 보입니다. 01번 문서 4-2절의 "직접 new 해서 연결하기"를 이 파일이 대신 보여줍니다.
- 실무에서는 `@Service` 정도는 허용하는 팀도 많습니다. 정답이 아니라 선택입니다.

`Clock` 을 주입받는 것도 같은 이유입니다. `Instant.now()` 를 직접 부르면 테스트에서 시간을 고정할 수 없습니다.

## 5. 트랜잭션에 대해

`validate()` 는 "조회 → 저장 → 발행" 인데 하나의 DB 트랜잭션으로 묶여 있지 않습니다.
학습용으로 단순하게 두었고, 저장은 Spring Data 의 `save()` 가 자체 트랜잭션으로 처리합니다.
"DB 저장은 됐는데 Kafka 발행 전에 죽으면?" 문제는 07번 문서의 Outbox 패턴에서 다룹니다.

## 기억이 흐릿할 때 다시 볼 것

- 서비스 = 흐름, 도메인 = 판단, 어댑터 = 기술.
- 포트 인터페이스는 application 이 소유하고 자기 언어로 정의한다.
- 컨슈머가 부르는 유스케이스는 항상 "두 번 불려도 괜찮은가?" 를 먼저 생각한다.
