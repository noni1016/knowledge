package com.example.recordinghub.domain

import java.time.Instant

/** "언제 어떤 이벤트를 봤다"는 감사(audit) 기록 한 줄. */
data class AuditEntry(
    val eventType: String,
    val recordingId: RecordingId,
    val detail: String,
    val recordedAt: Instant,
)
