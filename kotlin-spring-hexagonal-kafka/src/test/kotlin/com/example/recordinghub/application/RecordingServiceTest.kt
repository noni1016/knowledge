package com.example.recordinghub.application

import com.example.recordinghub.application.port.inbound.RegisterRecordingCommand
import com.example.recordinghub.application.service.RecordingNotFoundException
import com.example.recordinghub.application.service.RecordingService
import com.example.recordinghub.domain.QualityPolicy
import com.example.recordinghub.domain.RecordingId
import com.example.recordinghub.domain.RecordingRegistered
import com.example.recordinghub.domain.RecordingStatus
import com.example.recordinghub.domain.RecordingValidated
import com.example.recordinghub.domain.SensorType
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** 애플리케이션 서비스 테스트: 진짜 도메인 + 가짜 어댑터. 여전히 Spring 없이 0.1초 안에 끝난다. */
class RecordingServiceTest {

    private val store = InMemoryRecordingStore()
    private val events = RecordingEventCollector()
    private val fixedClock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC)
    private val service = RecordingService(store, events, QualityPolicy(), fixedClock)

    private fun command(seconds: Long = 60, bytes: Long = 120_000_000) = RegisterRecordingCommand(
        vehicleId = "robotaxi-001",
        sensorType = SensorType.CAMERA,
        durationSeconds = seconds,
        sizeBytes = bytes,
        storageUri = "s3://bucket/run-1/front.mp4",
    )

    @Test
    @DisplayName("등록하면 저장되고 RecordingRegistered 이벤트가 나간다")
    fun registerSavesAndPublishes() {
        val recording = service.register(command())

        assertEquals(recording, store.findById(recording.id))
        val event = assertIs<RecordingRegistered>(events.events.single())
        assertEquals(recording.id, event.recordingId)
        assertEquals(Instant.parse("2026-01-01T00:00:00Z"), recording.registeredAt)
    }

    @Test
    @DisplayName("품질 검사를 통과하면 VALIDATED 가 되고 passed=true 이벤트가 나간다")
    fun validatePasses() {
        val recording = service.register(command())
        val validated = service.validate(recording.id)

        assertEquals(RecordingStatus.VALIDATED, validated.status)
        val event = assertIs<RecordingValidated>(events.events.last())
        assertTrue(event.passed)
    }

    @Test
    @DisplayName("품질 검사에 실패하면 REJECTED 가 되고 사유가 이벤트에 담긴다")
    fun validateRejects() {
        val recording = service.register(command(seconds = 3, bytes = 10))
        val result = service.validate(recording.id)

        assertEquals(RecordingStatus.REJECTED, result.status)
        val event = assertIs<RecordingValidated>(events.events.last())
        assertFalse(event.passed)
        assertTrue(event.reasons.isNotEmpty())
    }

    @Test
    @DisplayName("같은 메시지가 두 번 와도 두 번째는 아무 일도 하지 않는다 (멱등성)")
    fun validateIsIdempotent() {
        val recording = service.register(command())
        service.validate(recording.id)
        val savesBefore = store.saveCount
        val eventsBefore = events.events.size

        service.validate(recording.id)

        assertEquals(savesBefore, store.saveCount)
        assertEquals(eventsBefore, events.events.size)
    }

    @Test
    @DisplayName("없는 녹화를 검증하려 하면 RecordingNotFoundException")
    fun validateUnknown() {
        assertThrows<RecordingNotFoundException> { service.validate(RecordingId.new()) }
    }
}
