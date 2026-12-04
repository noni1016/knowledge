package com.example.recordinghub.application.port.outbound

import com.example.recordinghub.domain.AuditEntry

interface AuditLogStore {
    fun append(entry: AuditEntry): AuditEntry
    fun findRecent(limit: Int): List<AuditEntry>
}
