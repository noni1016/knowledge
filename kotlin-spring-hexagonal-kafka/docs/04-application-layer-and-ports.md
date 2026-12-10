# 04. 애플리케이션 계층과 포트 (`application/`)

이 계층에는 세 종류의 파일이 있습니다.

| 폴더 | 파일 | 한 줄 설명 |
|---|---|---|
| `port/inbound/` | `RegisterRecordingUseCase`, `GetRecordingQuery` | 바깥에서 이 앱에 **시킬 수 있는 일** 목록 (인터페이스) |
| `port/outbound/` | `RecordingStore`, `RecordingEventPublisher` | 이 앱이 바깥에 **부탁하는 일** 목록 (인터페이스) |
| `service/` | `RecordingService` | 위 약속들을 실제로 연결해서 일하는 클래스 |

## 1. 인터페이스가 처음이라면

인터페이스는 **"이런 함수가 있어야 한다"는 약속만 적고, 내용은 비워둔 것**입니다.

```kotlin
interface RecordingStore {
    fun save(recording: Recording): Recording
    fun findById(recordingId: RecordingId): Recording?
    fun findAll(): List<Recording>
}
```

이 약속을 지키는(구현하는) 클래스는 `: RecordingStore` 를 붙이고 함수 내용을 채웁니다.

```kotlin
class RecordingPersistenceAdapter(...) : RecordingStore {        // 진짜 DB 로 구현
    override fun save(recording: Recording) = repository.save(...)
}
class InMemoryRecordingStore : RecordingStore {                  // 테스트용으로 Map 에 구현
    override fun save(recording: Recording) { data[recording.id] = recording; ... }
}
```

`RecordingService` 는 `RecordingStore` 라는 **약속만** 알고 씁니다. 그래서 진짜 DB 를 넣어도, 테스트용 Map 을 넣어도 똑같이 동작합니다.
전원 콘센트를 생각하면 쉽습니다. 콘센트 모양(인터페이스)만 맞으면 어떤 기계든 꽂을 수 있습니다.

## 2. 인바운드 포트 = 유스케이스

```kotlin
interface RegisterRecordingUseCase {
    fun register(command: RegisterRecordingCommand): Recording
}
interface GetRecordingQuery {
    fun get(recordingId: RecordingId): Recording
    fun list(): List<Recording>
}
```

- 기능 하나당 인터페이스 하나. 파일 이름만 봐도 "이 앱이 무슨 일을 하는지" 보입니다: **등록하기, 조회하기**.
- 입력은 `RegisterRecordingCommand`. HTTP 요청 모양(`RegisterRecordingRequest`) 을 그대로 받지 않습니다.
  나중에 HTTP 가 아닌 다른 입구에서 등록 기능을 부를 때 HTTP 모양에 묶이지 않기 위해서입니다.

## 3. 아웃바운드 포트

```kotlin
interface RecordingStore { fun save(...); fun findById(...); fun findAll() }
interface RecordingEventPublisher { fun publish(event: RecordingRegistered) }
```

서비스가 "필요한 기능"을 **자기 언어로** 정의합니다. "DB 에 INSERT" 가 아니라 "저장해줘",
"Kafka 에 send" 가 아니라 "알려줘" 입니다. 어떻게 할지는 어댑터의 몫입니다.

## 4. `RecordingService`: 순서만 정한다

```kotlin
class RecordingService(
    private val recordingStore: RecordingStore,
    private val eventPublisher: RecordingEventPublisher,
    private val clock: Clock,
) : RegisterRecordingUseCase, GetRecordingQuery {

    override fun register(command: RegisterRecordingCommand): Recording {
        val recording = Recording.register(...)           // 1) 도메인 객체 만들기 (값 검사 포함)
        val saved = recordingStore.save(recording)        // 2) 저장해줘
        eventPublisher.publish(RecordingRegistered(...))  // 3) 알려줘
        return saved
    }

    override fun get(recordingId: RecordingId): Recording =
        recordingStore.findById(recordingId) ?: throw RecordingNotFoundException(recordingId)

    override fun list(): List<Recording> = recordingStore.findAll()
}
```

- `: RegisterRecordingUseCase, GetRecordingQuery` → 두 약속을 모두 이 클래스 하나가 지킵니다.
- 서비스에는 SQL 도, Kafka 코드도, HTTP 코드도 없습니다. **"만들고 → 저장하고 → 알린다"는 순서**만 있습니다.
- `?: throw ...` → `findById` 가 null(없음)을 돌려주면 예외를 던집니다. 이 예외는 나중에 404 응답이 됩니다.
- 값이 잘못되면 1)에서 예외가 나서 2), 3)은 실행되지 않습니다. 잘못된 데이터는 저장도 발행도 안 됩니다.

## 5. 왜 서비스에 `@Service` 를 안 붙였나

보통 Spring 예제는 `@Service class RecordingService` 로 씁니다. 이 프로젝트는 일부러 빼고
`config/ApplicationConfig.kt` 에서 `@Bean` 으로 등록합니다.

```kotlin
@Bean
fun recordingService(store: RecordingStore, publisher: RecordingEventPublisher, clock: Clock) =
    RecordingService(store, publisher, clock)
```

- application 계층이 Spring 을 import 하지 않게 됩니다 (ArchUnit 테스트가 이걸 검사함).
- "무엇을 무엇에 연결했는지"가 한 파일에 모여서 보입니다. 01번 문서 4-2절의 "직접 new 해서 연결하기"를 이 파일이 대신 보여줍니다.
- 실무에서는 `@Service` 정도는 허용하는 팀도 많습니다. 정답이 아니라 선택입니다.

`Clock`(시계)을 주입받는 것도 같은 이유입니다. `Instant.now()` 를 직접 부르면 테스트에서 시간을 고정할 수 없습니다.

## 6. 알아두면 좋은 한계: 저장과 발행 사이

`register()` 는 ① DB 저장 ② Kafka 발행을 차례로 합니다. ①과 ② 사이에 앱이 죽으면 DB 에는 있는데 Kafka 메시지는 안 나갑니다.
연습용이라 그대로 두었고, 해결 방법(Outbox 패턴)은 07번 문서 마지막 절에 있습니다.

## 기억이 흐릿할 때 다시 볼 것

- 서비스 = 순서, 도메인 = 규칙, 어댑터 = 기술.
- 포트 인터페이스는 application 이 소유하고 자기 언어로 정의한다.
- 서비스는 약속(인터페이스)만 알기 때문에 진짜 DB 대신 가짜를 끼워서 테스트할 수 있다.
