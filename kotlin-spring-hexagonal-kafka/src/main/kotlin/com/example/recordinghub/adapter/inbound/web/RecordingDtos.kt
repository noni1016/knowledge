package com.example.recordinghub.adapter.inbound.web

import com.example.recordinghub.application.port.inbound.RegisterRecordingCommand
import com.example.recordinghub.domain.AuditEntry
import com.example.recordinghub.domain.Recording
import com.example.recordinghub.domain.SensorType
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import java.time.Instant

/**
 * HTTP 요청/응답 모양 (FastAPI 의 Pydantic 모델과 같은 역할).
 * @field:NotBlank 등은 Pydantic 의 Field(min_length=1) 같은 입력 검증이다.
 */
data class RegisterRecordingRequest(
    @field:NotBlank val vehicleId: String,
    @field:NotNull val sensorType: SensorType,
    @field:Min(0) val durationSeconds: Long,
    @field:Min(0) val sizeBytes: Long,
    @field:NotBlank val storageUri: String,
) {
    fun toCommand() = RegisterRecordingCommand(vehicleId, sensorType, durationSeconds, sizeBytes, storageUri)
}

data class RecordingResponse(
    val id: String,
    val vehicleId: String,
    val sensorType: SensorType,
    val durationSeconds: Long,
    val sizeBytes: Long,
    val storageUri: String,
    val status: String,
    val rejectReasons: List<String>,
    val registeredAt: Instant,
) {
    companion object {
        fun from(r: Recording) = RecordingResponse(
            id = r.id.toString(),
            vehicleId = r.vehicleId,
            sensorType = r.sensorType,
            durationSeconds = r.durationSeconds,
            sizeBytes = r.sizeBytes,
            storageUri = r.storageUri,
            status = r.status.name,
            rejectReasons = r.rejectReasons,
            registeredAt = r.registeredAt,
        )
    }
}

data class AuditEntryResponse(
    val eventType: String,
    val recordingId: String,
    val detail: String,
    val recordedAt: Instant,
) {
    companion object {
        fun from(e: AuditEntry) = AuditEntryResponse(e.eventType, e.recordingId.toString(), e.detail, e.recordedAt)
    }
}
