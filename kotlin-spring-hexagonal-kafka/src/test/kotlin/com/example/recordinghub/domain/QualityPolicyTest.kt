package com.example.recordinghub.domain

import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class QualityPolicyTest {

    private val policy = QualityPolicy()

    private fun recording(sensor: SensorType, seconds: Long, bytes: Long, uri: String = "s3://bucket/a.bag") =
        Recording.register("robotaxi-001", sensor, seconds, bytes, uri)

    @Test
    @DisplayName("정상적인 카메라 녹화는 통과한다")
    fun normalCameraPasses() {
        assertEquals(QualityResult.Passed, policy.evaluate(recording(SensorType.CAMERA, 60, 120_000_000)))
    }

    @Test
    @DisplayName("10초보다 짧으면 실패한다")
    fun tooShortFails() {
        val result = policy.evaluate(recording(SensorType.RADAR, 5, 1_000_000))
        assertIs<QualityResult.Failed>(result)
        assertTrue(result.reasons.any { "짧습니다" in it })
    }

    @Test
    @DisplayName("센서 대비 데이터량이 너무 적으면 실패한다 (센서 드랍 의심)")
    fun lowDataRateFails() {
        val result = policy.evaluate(recording(SensorType.LIDAR, 60, 1_000))
        assertIs<QualityResult.Failed>(result)
        assertTrue(result.reasons.any { "데이터량" in it })
    }

    @Test
    @DisplayName("실패 사유가 여러 개면 전부 모아서 알려준다")
    fun collectsAllReasons() {
        val result = policy.evaluate(recording(SensorType.CAMERA, 1, 10, uri = "ftp://old-server/a.bag"))
        assertIs<QualityResult.Failed>(result)
        assertEquals(3, result.reasons.size)
    }
}
