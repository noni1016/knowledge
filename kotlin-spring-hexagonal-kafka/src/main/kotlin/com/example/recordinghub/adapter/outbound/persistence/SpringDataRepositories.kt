package com.example.recordinghub.adapter.outbound.persistence

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

/**
 * Spring Data JPA 리포지토리. 인터페이스만 선언하면 구현(SQL)을 Spring 이 만들어 준다.
 *   save(entity)       → INSERT (없으면) 또는 UPDATE (있으면)    ← JpaRepository 에 기본으로 있음
 *   findById(id)       → SELECT * FROM recordings WHERE id = ?  ← JpaRepository 에 기본으로 있음
 *   findAllByOrderByRegisteredAtDesc()                          ← 메서드 이름을 보고 Spring 이 SQL 을 만듦
 *                      → SELECT * FROM recordings ORDER BY registered_at DESC
 *
 * 주의: 이건 "어댑터 내부 도구"다. 애플리케이션 계층은 이걸 직접 쓰지 않고 RecordingStore 포트만 본다.
 */
interface RecordingJpaRepository : JpaRepository<RecordingJpaEntity, UUID> {
    fun findAllByOrderByRegisteredAtDesc(): List<RecordingJpaEntity>
}
