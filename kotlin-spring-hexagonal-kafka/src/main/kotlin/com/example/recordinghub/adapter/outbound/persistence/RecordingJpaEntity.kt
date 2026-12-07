package com.example.recordinghub.adapter.outbound.persistence

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

/**
 * DB 테이블과 1:1 로 대응하는 JPA 엔티티. 이 클래스의 필드 하나 = recordings 테이블의 컬럼 하나.
 * JPA 가 이 클래스를 보고 INSERT/SELECT SQL 을 대신 만들어 준다.
 *
 * 도메인 Recording 과 일부러 다른 클래스로 둔다.
 *   - JPA 는 "인자 없는 생성자", "var 필드" 같은 제약을 요구하는데 이걸 도메인에 퍼뜨리고 싶지 않다.
 *   - 테이블 구조(예: 사유를 문자열 하나로 저장)는 DB 사정이지 비즈니스 규칙이 아니다.
 * 변환은 RecordingPersistenceAdapter 가 한다.
 */
@Entity
@Table(name = "recordings")
class RecordingJpaEntity(
    @Id
    var id: UUID,

    @Column(nullable = false)
    var vehicleId: String,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var sensorType: com.example.recordinghub.domain.SensorType,

    var durationSeconds: Long,
    var sizeBytes: Long,

    @Column(nullable = false, length = 1024)
    var storageUri: String,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: com.example.recordinghub.domain.RecordingStatus,

    /** 반려 사유 여러 개를 줄바꿈으로 이어서 한 컬럼에 저장 (학습용으로 단순화). */
    @Column(length = 4000)
    var rejectReasons: String,

    var registeredAt: Instant,
)
