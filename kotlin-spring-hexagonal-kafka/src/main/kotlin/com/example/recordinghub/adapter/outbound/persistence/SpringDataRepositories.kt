package com.example.recordinghub.adapter.outbound.persistence

import com.example.recordinghub.domain.RecordingStatus
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

/**
 * Spring Data JPA 리포지토리. 인터페이스만 선언하면 구현(SQL)을 Spring 이 메서드 이름을 보고 만들어 준다.
 *   findAllByStatusOrderByRegisteredAtDesc → SELECT ... WHERE status = ? ORDER BY registered_at DESC
 *
 * 주의: 이건 "어댑터 내부 도구"다. 애플리케이션 계층은 이걸 직접 쓰지 않고 RecordingStore 포트만 본다.
 */
interface RecordingJpaRepository : JpaRepository<RecordingJpaEntity, UUID> {
    fun findAllByOrderByRegisteredAtDesc(): List<RecordingJpaEntity>
    fun findAllByStatusOrderByRegisteredAtDesc(status: RecordingStatus): List<RecordingJpaEntity>
}

interface AuditLogJpaRepository : JpaRepository<AuditLogJpaEntity, Long> {
    fun findAllByOrderByIdDesc(pageable: Pageable): List<AuditLogJpaEntity>
}
