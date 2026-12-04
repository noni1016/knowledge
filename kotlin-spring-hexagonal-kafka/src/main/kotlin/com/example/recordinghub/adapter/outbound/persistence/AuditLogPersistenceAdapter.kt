package com.example.recordinghub.adapter.outbound.persistence

import com.example.recordinghub.application.port.outbound.AuditLogStore
import com.example.recordinghub.domain.AuditEntry
import com.example.recordinghub.domain.RecordingId
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Component

@Component
class AuditLogPersistenceAdapter(
    private val repository: AuditLogJpaRepository,
) : AuditLogStore {

    override fun append(entry: AuditEntry): AuditEntry {
        repository.save(
            AuditLogJpaEntity(
                eventType = entry.eventType,
                recordingId = entry.recordingId.value,
                detail = entry.detail,
                recordedAt = entry.recordedAt,
            ),
        )
        return entry
    }

    override fun findRecent(limit: Int): List<AuditEntry> =
        repository.findAllByOrderByIdDesc(PageRequest.of(0, limit)).map {
            AuditEntry(it.eventType, RecordingId(it.recordingId), it.detail, it.recordedAt)
        }
}
