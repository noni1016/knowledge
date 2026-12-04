package com.example.recordinghub.adapter.outbound.persistence

import com.example.recordinghub.application.port.outbound.RecordingStore
import com.example.recordinghub.domain.Recording
import com.example.recordinghub.domain.RecordingId
import com.example.recordinghub.domain.RecordingStatus
import org.springframework.stereotype.Component

/**
 * 아웃바운드 어댑터: RecordingStore 포트를 JPA 로 구현한다.
 * 하는 일은 "도메인 객체 ↔ JPA 엔티티" 변환 + Spring Data 호출뿐이다.
 */
@Component
class RecordingPersistenceAdapter(
    private val repository: RecordingJpaRepository,
) : RecordingStore {

    override fun save(recording: Recording): Recording = repository.save(recording.toEntity()).toDomain()

    override fun findById(recordingId: RecordingId): Recording? =
        repository.findById(recordingId.value).orElse(null)?.toDomain()

    override fun findAll(status: RecordingStatus?): List<Recording> =
        (if (status == null) repository.findAllByOrderByRegisteredAtDesc() else repository.findAllByStatusOrderByRegisteredAtDesc(status))
            .map { it.toDomain() }

    private fun Recording.toEntity() = RecordingJpaEntity(
        id = id.value,
        vehicleId = vehicleId,
        sensorType = sensorType,
        durationSeconds = durationSeconds,
        sizeBytes = sizeBytes,
        storageUri = storageUri,
        status = status,
        rejectReasons = rejectReasons.joinToString("\n"),
        registeredAt = registeredAt,
    )

    private fun RecordingJpaEntity.toDomain() = Recording.restore(
        id = RecordingId(id),
        vehicleId = vehicleId,
        sensorType = sensorType,
        durationSeconds = durationSeconds,
        sizeBytes = sizeBytes,
        storageUri = storageUri,
        status = status,
        rejectReasons = if (rejectReasons.isBlank()) emptyList() else rejectReasons.split("\n"),
        registeredAt = registeredAt,
    )
}
