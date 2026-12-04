package com.example.recordinghub.adapter.inbound.web

import com.example.recordinghub.application.port.inbound.AuditLogUseCase
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/audit-logs")
class AuditLogController(
    private val auditLogUseCase: AuditLogUseCase,
) {
    @GetMapping
    fun recent(@RequestParam(defaultValue = "50") limit: Int): List<AuditEntryResponse> =
        auditLogUseCase.recent(limit).map(AuditEntryResponse::from)
}
