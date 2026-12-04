package com.example.recordinghub.domain

import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.test.assertEquals

/**
 * 도메인 테스트: Spring 도, DB 도, Kafka 도 없이 순수 Kotlin 객체만으로 돈다. 그래서 가장 빠르다.
 * (pytest 로 순수 함수 테스트하는 것과 똑같은 느낌)
 *
 * 테스트 이름은 영어 + @DisplayName(한글) 조합으로 썼다.
 * 백틱 한글 함수명(`등록하면 REGISTERED`)은 OS 로케일이 UTF-8 이 아니면 컴파일이 깨질 수 있기 때문.
 */
class RecordingTest {

    private fun newRecording() = Recording.register(
        vehicleId = "robotaxi-001",
        sensorType = SensorType.LIDAR,
        durationSeconds = 60,
        sizeBytes = 60_000_000,
        storageUri = "s3://bucket/run-1/lidar.bag",
    )

    @Test
    @DisplayName("새로 등록하면 상태는 REGISTERED 다")
    fun registerStartsAsRegistered() {
        assertEquals(RecordingStatus.REGISTERED, newRecording().status)
    }

    @Test
    @DisplayName("길이가 음수면 등록 자체가 거부된다")
    fun negativeDurationIsRejectedOnRegister() {
        assertThrows<IllegalArgumentException> {
            Recording.register("v", SensorType.CAMERA, -1, 0, "s3://x")
        }
    }

    @Test
    @DisplayName("검증 완료된 녹화는 다시 반려할 수 없다")
    fun cannotRejectAfterValidated() {
        val recording = newRecording()
        recording.markValidated()
        assertThrows<IllegalStateException> { recording.reject(listOf("too late")) }
    }

    @Test
    @DisplayName("반려하면 사유가 함께 기록된다")
    fun rejectKeepsReasons() {
        val recording = newRecording()
        recording.reject(listOf("too short"))
        assertEquals(RecordingStatus.REJECTED, recording.status)
        assertEquals(listOf("too short"), recording.rejectReasons)
    }
}
