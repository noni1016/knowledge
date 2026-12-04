package com.example.recordinghub.application.port.outbound

import com.example.recordinghub.domain.Recording
import com.example.recordinghub.domain.RecordingId
import com.example.recordinghub.domain.RecordingStatus

/**
 * 아웃바운드 포트: "애플리케이션이 바깥 세상에게 부탁하는 일".
 *
 * 애플리케이션은 "저장해줘 / 찾아줘"만 말하고, 그게 PostgreSQL 인지 메모리인지는 모른다.
 * 실제 구현은 adapter/outbound/persistence/RecordingPersistenceAdapter (JPA),
 * 테스트에서는 InMemoryRecordingStore (가짜) 가 맡는다.
 */
interface RecordingStore {
    fun save(recording: Recording): Recording
    fun findById(recordingId: RecordingId): Recording?
    fun findAll(status: RecordingStatus?): List<Recording>
}
