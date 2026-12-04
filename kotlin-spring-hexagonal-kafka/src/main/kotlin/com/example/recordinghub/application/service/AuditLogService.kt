package com.example.recordinghub.application.service

import com.example.recordinghub.application.port.inbound.AuditLogUseCase
import com.example.recordinghub.application.port.outbound.AuditLogStore
import com.example.recordinghub.domain.AuditEntry
import com.example.recordinghub.domain.RecordingId
import java.time.Clock

class AuditLogService(
    private val auditLogStore: AuditLogStore,
    private val clock: Clock,
) : AuditLogUseCase {

    override fun record(eventType: String, recordingId: RecordingId, detail: String): AuditEntry =
        auditLogStore.append(
            AuditEntry(eventType = eventType, recordingId = recordingId, detail = detail, recordedAt = clock.instant()),
        )

    override fun recent(limit: Int): List<AuditEntry> = auditLogStore.findRecent(limit.coerceIn(1, 500))
}
