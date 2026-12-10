package com.example.recordinghub.domain

import java.time.Instant

/**
 * 도메인 모델: 차량이 주행 중에 남긴 센서 녹화 파일 하나의 "메타데이터".
 * (실제 파일은 S3 같은 저장소에 있고, 여기서는 위치(storageUri)만 들고 있다.)
 *
 * 이 클래스에는 Spring, JPA, Kafka 가 전혀 등장하지 않는다. 이게 헥사고날의 핵심이다.
 * DB 를 바꾸든 Kafka 를 다른 것으로 바꾸든 이 파일은 그대로다.
 *
 * 규칙: 이 값들이 말이 안 되면(빈 차량 ID, 음수 길이 등) 객체 자체가 만들어지지 않는다.
 */
data class Recording(
    val id: RecordingId,
    val vehicleId: String,
    val sensorType: SensorType,
    val durationSeconds: Long,
    val sizeBytes: Long,
    val storageUri: String,
    val registeredAt: Instant,
) {
    // init 블록은 객체가 만들어질 때마다 실행된다. 여기서 규칙을 검사한다.
    init {
        require(vehicleId.isNotBlank()) { "vehicleId 는 비어 있을 수 없습니다." }
        require(durationSeconds >= 0) { "durationSeconds 는 0 이상이어야 합니다." }
        require(sizeBytes >= 0) { "sizeBytes 는 0 이상이어야 합니다." }
        require(storageUri.isNotBlank()) { "storageUri 는 비어 있을 수 없습니다." }
    }

    companion object {
        /**
         * 새 녹화를 등록할 때 쓰는 함수. 새 ID 를 만들어 붙여준다.
         * companion object 안의 함수라서 객체 없이 Recording.register(...) 로 부른다 (JS 의 static 과 같음).
         */
        fun register(
            vehicleId: String,
            sensorType: SensorType,
            durationSeconds: Long,
            sizeBytes: Long,
            storageUri: String,
            now: Instant,
        ): Recording = Recording(
            id = RecordingId.new(),
            vehicleId = vehicleId,
            sensorType = sensorType,
            durationSeconds = durationSeconds,
            sizeBytes = sizeBytes,
            storageUri = storageUri,
            registeredAt = now,
        )
    }
}
