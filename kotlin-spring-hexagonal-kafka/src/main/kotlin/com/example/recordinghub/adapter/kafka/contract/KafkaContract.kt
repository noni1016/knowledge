package com.example.recordinghub.adapter.kafka.contract

/**
 * Kafka 메시지의 "계약(contract)": 토픽 이름과 메시지(JSON) 모양.
 *
 * 도메인 이벤트(RecordingRegistered)를 그대로 JSON 으로 내보내지 않고 따로 만든 이유:
 *   - 이 메시지는 다른 팀/서비스가 읽는 "외부에 공개된 약속"이다.
 *   - 도메인 클래스 이름/필드를 바꿀 때마다 그걸 읽는 쪽 코드가 깨지면 안 된다.
 */
object KafkaTopics {
    const val RECORDING_REGISTERED = "recording.registered"
}

data class RecordingRegisteredMessage(
    val recordingId: String,
    val vehicleId: String,
    val sensorType: String,
    val storageUri: String,
    val occurredAt: String,
)
