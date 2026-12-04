package com.example.recordinghub.application

import com.example.recordinghub.application.port.outbound.RecordingEventPublisher
import com.example.recordinghub.application.port.outbound.RecordingStore
import com.example.recordinghub.domain.Recording
import com.example.recordinghub.domain.RecordingEvent
import com.example.recordinghub.domain.RecordingId
import com.example.recordinghub.domain.RecordingStatus

/**
 * 가짜(fake) 어댑터. 포트(인터페이스)만 맞추면 DB/Kafka 대신 끼워 넣을 수 있다.
 * 헥사고날 구조의 가장 큰 실용적 이점이 바로 이것: 비즈니스 흐름을 인프라 없이 테스트.
 */
class InMemoryRecordingStore : RecordingStore {
    private val data = linkedMapOf<RecordingId, Recording>()
    var saveCount = 0
        private set

    override fun save(recording: Recording): Recording {
        saveCount++
        data[recording.id] = recording
        return recording
    }

    override fun findById(recordingId: RecordingId): Recording? = data[recordingId]

    override fun findAll(status: RecordingStatus?): List<Recording> =
        data.values.filter { status == null || it.status == status }
}

class RecordingEventCollector : RecordingEventPublisher {
    val events = mutableListOf<RecordingEvent>()
    override fun publish(event: RecordingEvent) {
        events += event
    }
}
