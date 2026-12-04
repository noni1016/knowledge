package com.example.recordinghub.application.port.inbound

import com.example.recordinghub.domain.AuditEntry
import com.example.recordinghub.domain.RecordingId

/** 감사 로그 기록/조회. Kafka 의 audit 컨슈머 그룹이 record 를 호출한다. */
interface AuditLogUseCase {
    fun record(eventType: String, recordingId: RecordingId, detail: String): AuditEntry
    fun recent(limit: Int = 50): List<AuditEntry>
}
