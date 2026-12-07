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
 * DTO(Data Transfer Object): HTTP 로 주고받는 JSON 의 "모양"을 정의한 클래스.
 * 들어온 JSON 은 Spring 이 자동으로 이 클래스로 바꿔주고, 응답 클래스는 자동으로 JSON 이 된다.
 * @field:NotBlank(빈 문자열 금지), @field:Min(0)(0 이상) 은 입력 검증 규칙이다. 어기면 자동으로 400 응답.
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
