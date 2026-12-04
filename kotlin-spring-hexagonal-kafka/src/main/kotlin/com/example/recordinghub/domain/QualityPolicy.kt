package com.example.recordinghub.domain

/** 품질 검사 결과. sealed 라서 when 으로 분기할 때 Passed/Failed 를 빠짐없이 처리하도록 컴파일러가 강제한다. */
sealed interface QualityResult {
    data object Passed : QualityResult
    data class Failed(val reasons: List<String>) : QualityResult
}

/**
 * 녹화 데이터 품질 규칙 (도메인 서비스).
 *
 * 자율주행 데이터 파이프라인에서 흔히 하는 "이 녹화를 학습 데이터로 써도 되나?" 1차 검사를
 * 아주 단순하게 흉내 낸 것이다. 실제로는 프레임 드랍, 타임스탬프 역전, 센서 캘리브레이션 버전 등을 본다.
 */
class QualityPolicy(
    private val minDurationSeconds: Long = 10,
    private val maxDurationSeconds: Long = 3_600,
    private val allowedUriSchemes: Set<String> = setOf("s3://", "gs://", "file://"),
) {
    fun evaluate(recording: Recording): QualityResult {
        val reasons = buildList {
            if (recording.durationSeconds < minDurationSeconds) {
                add("녹화가 너무 짧습니다 (${recording.durationSeconds}s < ${minDurationSeconds}s)")
            }
            if (recording.durationSeconds > maxDurationSeconds) {
                add("녹화가 너무 깁니다 (${recording.durationSeconds}s > ${maxDurationSeconds}s). 잘라서 올려주세요")
            }
            val minRate = recording.sensorType.minBytesPerSecond
            if (recording.bytesPerSecond < minRate) {
                add("${recording.sensorType} 데이터량이 너무 적습니다 (${recording.bytesPerSecond} B/s < $minRate B/s). 센서 드랍 의심")
            }
            if (allowedUriSchemes.none { recording.storageUri.startsWith(it) }) {
                add("지원하지 않는 저장소 경로입니다: ${recording.storageUri}")
            }
        }
        return if (reasons.isEmpty()) QualityResult.Passed else QualityResult.Failed(reasons)
    }
}
