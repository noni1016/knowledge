package com.example.recordinghub.adapter.kafka.contract

/**
 * Kafka 메시지의 "계약(contract)": 토픽 이름과 메시지(JSON) 모양.
 *
 * 보내는 어댑터(outbound/kafka)와 받는 어댑터(inbound/kafka)가 둘 다 이걸 본다.
 * 도메인 이벤트(RecordingRegistered)를 그대로 JSON 으로 내보내지 않고 따로 만든 이유:
 *   - 도메인 클래스 이름/필드를 바꿀 때마다 다른 팀(컨슈머)의 코드가 깨지면 안 된다.
 *   - 메시지는 "외부에 공개된 API" 라서 도메인과 다른 속도로 바뀌어야 한다.
 * FastAPI 에서 SQLAlchemy 모델과 Pydantic 응답 스키마를 따로 두는 것과 같은 이유다.
 */
object KafkaTopics {
    const val RECORDING_REGISTERED = "recording.registered"
    const val RECORDING_VALIDATED = "recording.validated"

    /** 계속 실패하는 메시지가 옮겨지는 곳 (Dead Letter Topic). 예: recording.registered.dlt */
    const val DLT_SUFFIX = ".dlt"
}

object ConsumerGroups {
    /** 품질 검사 담당. 같은 그룹의 인스턴스가 여러 개면 파티션을 나눠서 처리한다. */
    const val VALIDATOR = "recording-validator"

    /** 감사 로그 담당. VALIDATOR 와 그룹이 다르므로 "같은 메시지를 따로 한 번 더" 받는다. */
    const val AUDIT = "recording-audit"
}

data class RecordingRegisteredMessage(
    val recordingId: String,
    val vehicleId: String,
    val sensorType: String,
    val occurredAt: String,
)

data class RecordingValidatedMessage(
    val recordingId: String,
    val passed: Boolean,
    val reasons: List<String>,
    val occurredAt: String,
)
