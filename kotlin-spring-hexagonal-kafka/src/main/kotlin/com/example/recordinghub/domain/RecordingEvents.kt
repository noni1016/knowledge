package com.example.recordinghub.domain

import java.time.Instant

/**
 * 도메인 이벤트: "이런 일이 이미 일어났다"는 사실. 그래서 이름이 과거형이다.
 *
 * 도메인은 이 이벤트가 Kafka 로 나가는지, 로그로 찍히는지 모른다.
 * 어떻게 내보낼지는 바깥(어댑터)이 결정한다.
 */
sealed interface RecordingEvent {
    val recordingId: RecordingId
    val occurredAt: Instant
}

data class RecordingRegistered(
    override val recordingId: RecordingId,
    val vehicleId: String,
    val sensorType: SensorType,
    override val occurredAt: Instant,
) : RecordingEvent

data class RecordingValidated(
    override val recordingId: RecordingId,
    val passed: Boolean,
    val reasons: List<String>,
    override val occurredAt: Instant,
) : RecordingEvent
