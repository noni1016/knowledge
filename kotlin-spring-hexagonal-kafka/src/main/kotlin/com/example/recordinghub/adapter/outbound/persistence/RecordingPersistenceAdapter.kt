package com.example.recordinghub.adapter.outbound.persistence

import com.example.recordinghub.application.port.outbound.RecordingStore
import com.example.recordinghub.domain.Recording
import com.example.recordinghub.domain.RecordingId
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

    override fun findAll(): List<Recording> = repository.findAllByOrderByRegisteredAtDesc().map { it.toDomain() }

    private fun Recording.toEntity() = RecordingJpaEntity(
        id = id.value,
        vehicleId = vehicleId,
        sensorType = sensorType,
        durationSeconds = durationSeconds,
        sizeBytes = sizeBytes,
        storageUri = storageUri,
        registeredAt = registeredAt,
    )

    private fun RecordingJpaEntity.toDomain() = Recording(
        id = RecordingId(id),
        vehicleId = vehicleId,
        sensorType = sensorType,
        durationSeconds = durationSeconds,
        sizeBytes = sizeBytes,
        storageUri = storageUri,
        registeredAt = registeredAt,
    )
}
