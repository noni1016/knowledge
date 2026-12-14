package com.example.recordingbasic

import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import java.time.Instant

/**
 * DTO(Data Transfer Object): HTTP 로 주고받는 JSON 의 "모양".   ← 요청/응답 JSON 형식은 여기서 정한다.
 *
 * 들어온 JSON 은 Spring 이 자동으로 RegisterRecordingRequest 로 바꿔주고,
 * 함수가 RecordingResponse 를 return 하면 자동으로 JSON 이 되어 나간다.
 *
 * 엔티티(Recording)를 그대로 JSON 으로 내보내지 않고 따로 두는 이유:
 * 클라이언트가 id, registeredAt 처럼 서버가 정해야 하는 값을 마음대로 보내지 못하게 하고,
 * DB 구조가 바뀌어도 API 모양은 그대로 유지하기 위해서다.
 */

/** POST /api/recordings 의 요청 본문 */
data class RegisterRecordingRequest(
    @field:NotBlank val vehicleId: String,   // 빈 문자열이면 400
    val sensorType: SensorType,              // CAMERA / LIDAR / RADAR 외의 값이면 400
    @field:Min(0) val durationSeconds: Long, // 음수면 400
    @field:Min(0) val sizeBytes: Long,
    @field:NotBlank val storageUri: String,
)

/** 응답 JSON */
data class RecordingResponse(
    val id: Long,
    val vehicleId: String,
    val sensorType: SensorType,
    val durationSeconds: Long,
    val sizeBytes: Long,
    val storageUri: String,
    val registeredAt: Instant,
) {
    companion object {
        // 엔티티 → 응답 JSON 모양으로 옮겨 담기. RecordingResponse.from(recording) 으로 부른다.
        fun from(r: Recording) = RecordingResponse(
            id = r.id!!, // 저장된 엔티티라 id 가 반드시 있다
            vehicleId = r.vehicleId,
            sensorType = r.sensorType,
            durationSeconds = r.durationSeconds,
            sizeBytes = r.sizeBytes,
            storageUri = r.storageUri,
            registeredAt = r.registeredAt,
        )
    }
}

/** 엔티티 → 응답 JSON 모양으로 옮겨 담기. recording.toResponse() 로 부른다. */
fun Recording.toResponse() = RecordingResponse(
    id = id!!, // 저장된 엔티티라 id 가 반드시 있다
    vehicleId = vehicleId,
    sensorType = sensorType,
    durationSeconds = durationSeconds,
    sizeBytes = sizeBytes,
    storageUri = storageUri,
    registeredAt = registeredAt,
)