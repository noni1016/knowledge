# 03. 도메인 계층 (`domain/`)

도메인 계층은 **"이 서비스가 다루는 세계의 규칙"** 만 담습니다.
여기 있는 파일들은 Spring, JPA, Kafka, JSON 을 전혀 모릅니다. 그래서 가장 오래 살아남는 코드입니다.

## 1. `Recording`: 상태를 가진 도메인 모델

```kotlin
class Recording private constructor(...) {
    var status: RecordingStatus = status
        private set                      // 밖에서 recording.status = ... 금지

    fun markValidated() {
        check(status == RecordingStatus.REGISTERED) { "..." }
        status = RecordingStatus.VALIDATED
    }
    fun reject(reasons: List<String>) { ... }

    companion object {
        fun register(...): Recording { require(...); ... }   // 새로 만들 때 (검증 O)
        fun restore(...): Recording                          // DB 에서 꺼낼 때 (검증 X)
    }
}
```

포인트:

- **생성자를 막고(`private constructor`) 팩토리 메서드로만 만들게** 했습니다.
  `register()` 는 입력값을 검증하고 상태를 `REGISTERED` 로 시작시킵니다.
- **상태 변경은 의미 있는 메서드로만** 합니다. `status = VALIDATED` 를 아무 데서나 쓰면
  "반려된 걸 다시 통과시키는" 버그가 생겨도 막을 방법이 없습니다.
- `require` 는 "입력값이 잘못됨"(→ `IllegalArgumentException` → HTTP 400),
  `check` 는 "지금 상태에서 할 수 없는 일"(→ `IllegalStateException` → HTTP 409) 입니다.

Python 으로 치면 Pydantic 모델처럼 필드만 있는 "데이터 주머니"가 아니라,
**데이터 + 그 데이터를 지키는 규칙**을 같이 가진 객체입니다.

## 2. `RecordingId`: value class

```kotlin
@JvmInline
value class RecordingId(val value: UUID)
```

그냥 `UUID` 를 써도 되지만, `fun validate(id: UUID)` 에 실수로 차량 ID 를 넣어도 컴파일러는 모릅니다.
`RecordingId` 로 감싸면 타입이 달라져서 컴파일 단계에서 걸립니다. 런타임에는 그냥 UUID 라 비용이 없습니다.
(Python 의 `NewType("RecordingId", UUID)` 와 비슷한데, 진짜로 강제된다는 점이 다릅니다.)

## 3. `QualityPolicy` 와 sealed `QualityResult`

```kotlin
sealed interface QualityResult {
    data object Passed : QualityResult
    data class Failed(val reasons: List<String>) : QualityResult
}
```

- 품질 규칙은 `Recording` 하나만 보고 판단할 수 있지만, 기준값(최소 10초 등)을 바꿀 수 있게 따로 뺐습니다.
- `sealed` 는 "결과는 이 두 종류뿐"이라고 컴파일러에게 알려줍니다.
  `when (result)` 에서 `Failed` 처리를 빼먹으면 컴파일 에러가 납니다.
- 실패 사유를 **하나에서 멈추지 않고 전부 모아서** 돌려줍니다. 데이터 엔지니어 입장에서 훨씬 쓸모 있습니다.

자율주행 데이터 파이프라인에서 실제로 하는 검사(프레임 드랍, 타임스탬프 역전, 캘리브레이션 버전 불일치 등)를
여기에 추가해 보는 게 09번 실습 과제 중 하나입니다.

## 4. 도메인 이벤트

```kotlin
data class RecordingRegistered(recordingId, vehicleId, sensorType, occurredAt) : RecordingEvent
data class RecordingValidated(recordingId, passed, reasons, occurredAt) : RecordingEvent
```

- 이름이 **과거형**입니다. "이미 일어난 사실"이라서 받는 쪽이 거절할 수 없습니다.
- 도메인은 이벤트가 Kafka 로 가는지 모릅니다. JSON 모양도 모릅니다.
  Kafka 메시지 모양은 `adapter/kafka/contract` 에 따로 있습니다 (07번).

## 기억이 흐릿할 때 다시 볼 것

- 도메인 클래스에 `import org.springframework` 나 `jakarta.persistence` 가 보이면 잘못된 것.
- 상태는 `private set` + 의미 있는 메서드로만 바꾼다.
- `require` → 400, `check` → 409 로 번역된다 (`ApiExceptionHandler`).
