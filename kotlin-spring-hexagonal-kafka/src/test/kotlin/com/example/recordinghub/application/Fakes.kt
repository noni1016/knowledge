package com.example.recordinghub.application

import com.example.recordinghub.application.port.outbound.RecordingEventPublisher
import com.example.recordinghub.application.port.outbound.RecordingStore
import com.example.recordinghub.domain.Recording
import com.example.recordinghub.domain.RecordingId
import com.example.recordinghub.domain.RecordingRegistered

/**
 * 가짜(fake) 어댑터. 포트(인터페이스)만 맞추면 DB/Kafka 대신 끼워 넣을 수 있다.
 * 헥사고날 구조의 가장 큰 실용적 이점이 바로 이것: 흐름을 DB/Kafka 없이 테스트.
 */
class InMemoryRecordingStore : RecordingStore {
    private val data = linkedMapOf<RecordingId, Recording>()   // DB 대신 Map 에 저장

    override fun save(recording: Recording): Recording {
        data[recording.id] = recording
        return recording
    }

    override fun findById(recordingId: RecordingId): Recording? = data[recordingId]

    override fun findAll(): List<Recording> = data.values.toList()
}

class RecordingEventCollector : RecordingEventPublisher {
    val events = mutableListOf<RecordingRegistered>()          // Kafka 대신 List 에 쌓기

    override fun publish(event: RecordingRegistered) {
        events += event
    }
}
