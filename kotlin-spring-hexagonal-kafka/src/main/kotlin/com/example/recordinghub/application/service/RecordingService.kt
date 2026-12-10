package com.example.recordinghub.application.service

import com.example.recordinghub.application.port.inbound.GetRecordingQuery
import com.example.recordinghub.application.port.inbound.RegisterRecordingCommand
import com.example.recordinghub.application.port.inbound.RegisterRecordingUseCase
import com.example.recordinghub.application.port.outbound.RecordingEventPublisher
import com.example.recordinghub.application.port.outbound.RecordingStore
import com.example.recordinghub.domain.Recording
import com.example.recordinghub.domain.RecordingId
import com.example.recordinghub.domain.RecordingRegistered
import java.time.Clock

/**
 * 애플리케이션 서비스: 유스케이스(인바운드 포트)를 실제로 구현하는 곳.
 *
 * 하는 일은 "순서 조율"뿐이다. register() 를 보면
 *   1) 도메인 객체를 만들고          (Recording.register)
 *   2) DB 에 저장하고                (recordingStore.save)
 *   3) Kafka 로 알린다               (eventPublisher.publish)
 *
 * 일부러 @Service 같은 Spring 어노테이션을 붙이지 않았다.
 * Spring 에 등록하는 일은 config/ApplicationConfig 가 한다.
 * 덕분에 이 클래스는 Spring 없이 `RecordingService(가짜store, 가짜publisher, ...)` 로 바로 테스트할 수 있다.
 */
class RecordingService(
    private val recordingStore: RecordingStore,
    private val eventPublisher: RecordingEventPublisher,
    private val clock: Clock,
) : RegisterRecordingUseCase, GetRecordingQuery {

    override fun register(command: RegisterRecordingCommand): Recording {
        // 1) 도메인 객체 만들기. 값이 이상하면 여기서 IllegalArgumentException 이 나서 멈춘다.
        val recording = Recording.register(
            vehicleId = command.vehicleId,
            sensorType = command.sensorType,
            durationSeconds = command.durationSeconds,
            sizeBytes = command.sizeBytes,
            storageUri = command.storageUri,
            now = clock.instant(),
        )
        // 2) DB 저장
        val saved = recordingStore.save(recording)
        // 3) Kafka 로 "등록됐다" 알리기
        eventPublisher.publish(
            RecordingRegistered(
                recordingId = saved.id,
                vehicleId = saved.vehicleId,
                sensorType = saved.sensorType,
                storageUri = saved.storageUri,
                occurredAt = clock.instant(),
            ),
        )
        return saved
    }

    override fun get(recordingId: RecordingId): Recording =
        recordingStore.findById(recordingId) ?: throw RecordingNotFoundException(recordingId)

    override fun list(): List<Recording> = recordingStore.findAll()
}
