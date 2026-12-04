package com.example.recordinghub.domain

import java.time.Instant

/**
 * 도메인 모델: 차량이 주행 중에 남긴 센서 녹화 파일 하나의 "메타데이터".
 * (실제 파일은 S3 같은 저장소에 있고, 여기서는 위치(storageUri)만 들고 있다.)
 *
 * 이 클래스에는 Spring, JPA, Kafka 가 전혀 등장하지 않는다. 이게 헥사고날의 핵심이다.
 * - DB 테이블이 바뀌어도, Kafka 를 다른 메시지 큐로 바꿔도 이 파일은 그대로다.
 * - 그래서 비즈니스 규칙(상태는 REGISTERED 에서만 바뀔 수 있다 등)을 여기에 모아둔다.
 *
 * 상태는 외부에서 마음대로 못 바꾸게 private set 으로 막고,
 * markValidated() / reject() 같은 "의미 있는 메서드"로만 바꾸게 한다.
 */
class Recording private constructor(
    val id: RecordingId,
    val vehicleId: String,
    val sensorType: SensorType,
    val durationSeconds: Long,
    val sizeBytes: Long,
    val storageUri: String,
    status: RecordingStatus,
    rejectReasons: List<String>,
    val registeredAt: Instant,
) {
    var status: RecordingStatus = status
        private set

    var rejectReasons: List<String> = rejectReasons
        private set

    /** 초당 데이터량. 품질 검사에 쓴다. */
    val bytesPerSecond: Long
        get() = if (durationSeconds == 0L) 0 else sizeBytes / durationSeconds

    fun markValidated() {
        check(status == RecordingStatus.REGISTERED) { "REGISTERED 상태에서만 검증 완료로 바꿀 수 있습니다. 현재: $status" }
        status = RecordingStatus.VALIDATED
    }

    fun reject(reasons: List<String>) {
        check(status == RecordingStatus.REGISTERED) { "REGISTERED 상태에서만 반려할 수 있습니다. 현재: $status" }
        require(reasons.isNotEmpty()) { "반려 사유가 최소 1개는 있어야 합니다." }
        status = RecordingStatus.REJECTED
        rejectReasons = reasons
    }

    companion object {
        /** 새 녹화 등록. 들어오는 값이 말이 안 되면(음수 길이 등) 여기서 바로 막는다. */
        fun register(
            vehicleId: String,
            sensorType: SensorType,
            durationSeconds: Long,
            sizeBytes: Long,
            storageUri: String,
            now: Instant = Instant.now(),
        ): Recording {
            require(vehicleId.isNotBlank()) { "vehicleId 는 비어 있을 수 없습니다." }
            require(durationSeconds >= 0) { "durationSeconds 는 0 이상이어야 합니다." }
            require(sizeBytes >= 0) { "sizeBytes 는 0 이상이어야 합니다." }
            require(storageUri.isNotBlank()) { "storageUri 는 비어 있을 수 없습니다." }
            return Recording(
                id = RecordingId.new(),
                vehicleId = vehicleId,
                sensorType = sensorType,
                durationSeconds = durationSeconds,
                sizeBytes = sizeBytes,
                storageUri = storageUri,
                status = RecordingStatus.REGISTERED,
                rejectReasons = emptyList(),
                registeredAt = now,
            )
        }

        /**
         * DB 에서 읽어온 값으로 다시 조립할 때 쓴다 (검증 없이 그대로 복원).
         * 영속성 어댑터만 이걸 호출해야 한다.
         */
        fun restore(
            id: RecordingId,
            vehicleId: String,
            sensorType: SensorType,
            durationSeconds: Long,
            sizeBytes: Long,
            storageUri: String,
            status: RecordingStatus,
            rejectReasons: List<String>,
            registeredAt: Instant,
        ): Recording = Recording(
            id, vehicleId, sensorType, durationSeconds, sizeBytes, storageUri, status, rejectReasons, registeredAt,
        )
    }
}
