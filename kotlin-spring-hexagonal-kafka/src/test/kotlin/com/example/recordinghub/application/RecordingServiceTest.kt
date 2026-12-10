package com.example.recordinghub.application

import com.example.recordinghub.application.port.inbound.RegisterRecordingCommand
import com.example.recordinghub.application.service.RecordingNotFoundException
import com.example.recordinghub.application.service.RecordingService
import com.example.recordinghub.domain.RecordingId
import com.example.recordinghub.domain.SensorType
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 애플리케이션 서비스 테스트: 진짜 도메인 + 가짜 어댑터. Spring 없이 0.1초 안에 끝난다. */
class RecordingServiceTest {

    private val store = InMemoryRecordingStore()
    private val events = RecordingEventCollector()
    private val fixedClock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC)
    private val service = RecordingService(store, events, fixedClock)

    private val command = RegisterRecordingCommand(
        vehicleId = "robotaxi-001",
        sensorType = SensorType.CAMERA,
        durationSeconds = 60,
        sizeBytes = 120_000_000,
        storageUri = "s3://bucket/run-1/front.mp4",
    )

    @Test
    @DisplayName("등록하면 DB(가짜)에 저장된다")
    fun registerSaves() {
        val recording = service.register(command)
        assertEquals(recording, store.findById(recording.id))
    }

    @Test
    @DisplayName("등록하면 RecordingRegistered 이벤트가 정확히 1개 나간다")
    fun registerPublishesEvent() {
        val recording = service.register(command)

        val event = events.events.single()
        assertEquals(recording.id, event.recordingId)
        assertEquals("robotaxi-001", event.vehicleId)
    }

    @Test
    @DisplayName("값이 잘못되면 저장도 발행도 하지 않는다")
    fun invalidCommandDoesNothing() {
        assertThrows<IllegalArgumentException> { service.register(command.copy(durationSeconds = -1)) }
        assertTrue(store.findAll().isEmpty())
        assertTrue(events.events.isEmpty())
    }

    @Test
    @DisplayName("등록한 녹화를 ID 로 조회할 수 있다")
    fun getAfterRegister() {
        val recording = service.register(command)
        assertEquals(recording, service.get(recording.id))
    }

    @Test
    @DisplayName("없는 ID 를 조회하면 RecordingNotFoundException")
    fun getUnknown() {
        assertThrows<RecordingNotFoundException> { service.get(RecordingId.new()) }
    }
}
