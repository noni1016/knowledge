package com.example.recordingbasic

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import java.time.Instant

/** 센서 종류. 정해진 값만 받도록 enum 으로 둔다. 목록에 없는 값이 오면 400 응답. */
enum class SensorType { CAMERA, LIDAR, RADAR }

/**
 * DB 테이블 한 줄(row) = 이 클래스 객체 하나.   ← 이 파일이 "데이터의 모양"을 정한다.
 *
 * @Entity 를 붙이면 JPA 가 이 클래스를 보고 recording 테이블을 만들고,
 * 저장/조회할 때 INSERT/SELECT SQL 을 대신 만들어 준다.
 * 필드 하나 = 컬럼 하나.
 *
 *   id               BIGINT  (자동 증가: 1, 2, 3, ...)
 *   vehicle_id       VARCHAR
 *   sensor_type      VARCHAR ('CAMERA' 같은 문자열로 저장)
 *   duration_seconds BIGINT
 *   size_bytes       BIGINT
 *   storage_uri      VARCHAR
 *   registered_at    TIMESTAMP
 *
 * (헥사고날 버전에서는 이 클래스가 domain/Recording 과 RecordingJpaEntity 두 개로 나뉘어 있다.
 *  여기서는 단순하게 하나로 합쳤다.)
 */
@Entity
class Recording(
    @Column(nullable = false)
    var vehicleId: String,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var sensorType: SensorType,

    var durationSeconds: Long,
    var sizeBytes: Long,

    @Column(nullable = false, length = 1024)
    var storageUri: String,

    var registeredAt: Instant = Instant.now(),

    // 기본키. 저장하기 전에는 null 이고, DB 에 저장되는 순간 1, 2, 3... 번호가 붙는다.
    @Id
    @GeneratedValue
    var id: Long? = null,
)
