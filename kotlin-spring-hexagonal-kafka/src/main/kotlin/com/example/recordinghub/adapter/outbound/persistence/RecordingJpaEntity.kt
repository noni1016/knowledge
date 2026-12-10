package com.example.recordinghub.adapter.outbound.persistence

import com.example.recordinghub.domain.SensorType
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
 * JPA 는 "인자 없는 생성자", "var 필드" 같은 제약을 요구하는데 이걸 도메인에 퍼뜨리고 싶지 않아서다.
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
    var sensorType: SensorType,

    var durationSeconds: Long,
    var sizeBytes: Long,

    @Column(nullable = false, length = 1024)
    var storageUri: String,

    var registeredAt: Instant,
)
