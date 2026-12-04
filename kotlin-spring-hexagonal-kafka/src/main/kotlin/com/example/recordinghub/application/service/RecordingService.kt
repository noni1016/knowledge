package com.example.recordinghub.application.service

import com.example.recordinghub.application.port.inbound.GetRecordingQuery
import com.example.recordinghub.application.port.inbound.RegisterRecordingCommand
import com.example.recordinghub.application.port.inbound.RegisterRecordingUseCase
import com.example.recordinghub.application.port.inbound.ValidateRecordingUseCase
import com.example.recordinghub.application.port.outbound.RecordingEventPublisher
import com.example.recordinghub.application.port.outbound.RecordingStore
import com.example.recordinghub.domain.QualityPolicy
import com.example.recordinghub.domain.QualityResult
import com.example.recordinghub.domain.Recording
import com.example.recordinghub.domain.RecordingId
import com.example.recordinghub.domain.RecordingRegistered
import com.example.recordinghub.domain.RecordingStatus
import com.example.recordinghub.domain.RecordingValidated
import java.time.Clock

/**
 * 애플리케이션 서비스: 유스케이스(인바운드 포트)를 실제로 구현하는 곳.
 *
 * 하는 일은 "순서 조율"뿐이다.
 *   1) 아웃바운드 포트로 데이터를 가져오고
 *   2) 도메인 객체에게 규칙 판단을 맡기고
 *   3) 결과를 저장하고 이벤트를 내보낸다.
 *
 * 일부러 @Service 같은 Spring 어노테이션을 붙이지 않았다.
 * Spring 에 등록하는 일은 config/ApplicationConfig 가 한다.
 * 덕분에 이 클래스는 Spring 없이 `RecordingService(가짜store, 가짜publisher, ...)` 로 바로 테스트할 수 있다.
 */
class RecordingService(
    private val recordingStore: RecordingStore,
    private val eventPublisher: RecordingEventPublisher,
    private val qualityPolicy: QualityPolicy,
    private val clock: Clock,
) : RegisterRecordingUseCase, ValidateRecordingUseCase, GetRecordingQuery {

    override fun register(command: RegisterRecordingCommand): Recording {
        val recording = Recording.register(
            vehicleId = command.vehicleId,
            sensorType = command.sensorType,
            durationSeconds = command.durationSeconds,
            sizeBytes = command.sizeBytes,
            storageUri = command.storageUri,
            now = clock.instant(),
        )
        val saved = recordingStore.save(recording)
        eventPublisher.publish(
            RecordingRegistered(
                recordingId = saved.id,
                vehicleId = saved.vehicleId,
                sensorType = saved.sensorType,
                occurredAt = clock.instant(),
            ),
        )
        return saved
    }

    override fun validate(recordingId: RecordingId): Recording {
        val recording = recordingStore.findById(recordingId) ?: throw RecordingNotFoundException(recordingId)

        // Kafka 는 "최소 한 번(at-least-once)" 전달이라 같은 메시지가 두 번 올 수 있다.
        // 이미 처리된 녹화면 아무것도 안 하고 돌려준다 (= 멱등성, idempotency).
        if (recording.status != RecordingStatus.REGISTERED) return recording

        when (val result = qualityPolicy.evaluate(recording)) {
            QualityResult.Passed -> recording.markValidated()
            is QualityResult.Failed -> recording.reject(result.reasons)
        }
        val saved = recordingStore.save(recording)
        eventPublisher.publish(
            RecordingValidated(
                recordingId = saved.id,
                passed = saved.status == RecordingStatus.VALIDATED,
                reasons = saved.rejectReasons,
                occurredAt = clock.instant(),
            ),
        )
        return saved
    }

    override fun get(recordingId: RecordingId): Recording =
        recordingStore.findById(recordingId) ?: throw RecordingNotFoundException(recordingId)

    override fun list(status: RecordingStatus?): List<Recording> = recordingStore.findAll(status)
}
