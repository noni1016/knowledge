package com.example.recordinghub.domain

import java.util.UUID

/**
 * 녹화 데이터의 식별자.
 *
 * 그냥 UUID 를 써도 되지만, value class 로 감싸면
 * "vehicleId 자리에 recordingId 를 넣는" 실수를 컴파일러가 막아준다.
 * (런타임에는 UUID 그대로라 비용이 거의 없다.)
 */
@JvmInline
value class RecordingId(val value: UUID) {
    override fun toString(): String = value.toString()

    companion object {
        fun new(): RecordingId = RecordingId(UUID.randomUUID())
        fun from(raw: String): RecordingId = RecordingId(UUID.fromString(raw))
    }
}
