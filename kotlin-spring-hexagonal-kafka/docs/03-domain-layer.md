# 03. 도메인 계층 (`domain/`)

도메인 계층은 **"이 서비스가 다루는 대상과 그 규칙"** 만 담습니다.
여기 있는 파일들은 Spring, JPA, Kafka, JSON 을 전혀 모릅니다. 그래서 기술을 바꿔도 가장 오래 살아남는 코드입니다.

파일은 4개뿐입니다.

| 파일 | 내용 |
|---|---|
| `Recording.kt` | 녹화 메타데이터 한 건 + 값 검사 규칙 |
| `RecordingId.kt` | 녹화 ID (UUID 를 감싼 타입) |
| `SensorType.kt` | 센서 종류 `CAMERA`, `LIDAR`, `RADAR` |
| `RecordingRegistered.kt` | "녹화가 등록됐다"는 이벤트 |

## 1. `Recording`: 녹화 한 건

```kotlin
data class Recording(
    val id: RecordingId,
    val vehicleId: String,
    val sensorType: SensorType,
    val durationSeconds: Long,
    val sizeBytes: Long,
    val storageUri: String,
    val registeredAt: Instant,
) {
    init {
        require(vehicleId.isNotBlank()) { "vehicleId 는 비어 있을 수 없습니다." }
        require(durationSeconds >= 0) { "durationSeconds 는 0 이상이어야 합니다." }
        ...
    }

    companion object {
        fun register(vehicleId, sensorType, ..., now): Recording = Recording(id = RecordingId.new(), ...)
    }
}
```

하나씩 읽으면:

- **`data class`**: 값을 담는 클래스. `val` 이라 한 번 만들면 값이 바뀌지 않습니다.
- **`init { }`**: 객체가 만들어질 때마다 자동으로 실행되는 블록입니다. 여기서 규칙을 검사합니다.
  `require(조건)` 이 거짓이면 `IllegalArgumentException` 이 나고 객체가 만들어지지 않습니다.
  그래서 **"말이 안 되는 녹화 객체"는 프로그램 안에 존재할 수 없습니다.** 이 에러는 나중에 HTTP 400 응답이 됩니다 (05번).
- **`companion object { fun register() }`**: 객체 없이 `Recording.register(...)` 로 부르는 함수입니다 (JS 의 `static`).
  새 녹화를 등록할 때 새 ID 를 만들어 붙여주는 역할만 합니다.

> 규칙이 왜 컨트롤러가 아니라 여기 있나?
> 컨트롤러에도 `@NotBlank` 같은 입력 검사가 있지만, 그건 HTTP 로 들어올 때만 적용됩니다.
> 도메인에 두면 HTTP 든, 나중에 추가할 다른 입구든, 테스트 코드든 **어디서 만들어도 반드시 검사**됩니다.

## 2. `RecordingId`: value class

```kotlin
@JvmInline
value class RecordingId(val value: UUID)
```

그냥 `UUID` 를 써도 되지만, `fun get(id: UUID)` 에 실수로 다른 UUID 를 넣어도 컴파일러는 모릅니다.
`RecordingId` 로 감싸면 타입이 달라져서 컴파일 단계에서 걸립니다. 실행할 때는 그냥 UUID 라 비용이 없습니다.

## 3. `RecordingRegistered`: 도메인 이벤트

```kotlin
data class RecordingRegistered(recordingId, vehicleId, sensorType, storageUri, occurredAt)
```

- 이름이 **과거형**입니다. "이미 일어난 사실"을 뜻합니다.
- 도메인은 이 이벤트가 Kafka 로 가는지 모릅니다. JSON 모양도 모릅니다.
  "Kafka 로 보낸다"는 결정과 JSON 변환은 어댑터(`RecordingKafkaPublisher`)가 합니다 (07번).

## 기억이 흐릿할 때 다시 볼 것

- 도메인 파일에 `import org.springframework` 나 `jakarta.persistence` 가 보이면 잘못된 것.
- 값 검사 규칙은 `init { require(...) }` 에. 잘못된 객체는 아예 만들어지지 않는다.
- `require` 실패 → `IllegalArgumentException` → `ApiExceptionHandler` 가 400 으로 바꾼다.
