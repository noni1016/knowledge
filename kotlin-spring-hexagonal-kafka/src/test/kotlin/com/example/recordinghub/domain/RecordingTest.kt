package com.example.recordinghub.domain

import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * 도메인 테스트: Spring 도, DB 도, Kafka 도 없이 순수 Kotlin 객체만으로 돈다. 그래서 가장 빠르다.
 *
 * 테스트 이름은 영어 + @DisplayName(한글) 조합으로 썼다.
 * 백틱 한글 함수명(`등록하면 ...`)은 OS 로케일이 UTF-8 이 아니면 컴파일이 깨질 수 있기 때문.
 */
class RecordingTest {

    private val now = Instant.parse("2026-01-01T00:00:00Z")

    @Test
    @DisplayName("register 로 만들면 새 ID 와 입력값이 그대로 들어간다")
    fun registerKeepsValues() {
        val recording = Recording.register("robotaxi-001", SensorType.LIDAR, 60, 60_000_000, "s3://bucket/a.bag", now)

        assertEquals("robotaxi-001", recording.vehicleId)
        assertEquals(SensorType.LIDAR, recording.sensorType)
        assertEquals(now, recording.registeredAt)
    }

    @Test
    @DisplayName("register 를 두 번 부르면 ID 가 서로 다르다")
    fun eachRegisterGetsNewId() {
        val a = Recording.register("v", SensorType.CAMERA, 1, 1, "s3://x", now)
        val b = Recording.register("v", SensorType.CAMERA, 1, 1, "s3://x", now)
        assertNotEquals(a.id, b.id)
    }

    @Test
    @DisplayName("길이가 음수면 객체가 만들어지지 않는다")
    fun negativeDurationIsRejected() {
        assertThrows<IllegalArgumentException> {
            Recording.register("v", SensorType.CAMERA, -1, 0, "s3://x", now)
        }
    }

    @Test
    @DisplayName("차량 ID 가 비어 있으면 객체가 만들어지지 않는다")
    fun blankVehicleIdIsRejected() {
        assertThrows<IllegalArgumentException> {
            Recording.register(" ", SensorType.CAMERA, 1, 0, "s3://x", now)
        }
    }
}
