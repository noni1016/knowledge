package com.example.recordinghub.domain

import java.time.Instant

/**
 * 도메인 이벤트: "녹화가 등록됐다"는 이미 일어난 사실. 그래서 이름이 과거형이다.
 *
 * 도메인은 이 이벤트가 Kafka 로 나가는지 모른다. 어떻게 내보낼지는 바깥(어댑터)이 결정한다.
 */
data class RecordingRegistered(
    val recordingId: RecordingId,
    val vehicleId: String,
    val sensorType: SensorType,
    val storageUri: String,
    val occurredAt: Instant,
)
