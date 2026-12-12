package com.example.recordingbasic

import org.springframework.data.jpa.repository.JpaRepository

/**
 * DB 담당.   ← "저장하고 꺼내오는" 일은 전부 여기를 거친다.
 *
 * 놀랍게도 내용이 비어 있다. JpaRepository<Recording, Long> 을 상속하기만 하면
 * Spring Data JPA 가 실행할 때 구현체를 자동으로 만들어 준다. 그래서 아래 함수들을 공짜로 쓸 수 있다.
 *
 *   save(recording)   → INSERT (이미 있으면 UPDATE)
 *   findById(id)      → SELECT ... WHERE id = ?
 *   findAll()         → SELECT * FROM recording
 *   deleteById(id)    → DELETE ... WHERE id = ?
 *
 * <Recording, Long> 은 "Recording 테이블을 다루고, 기본키 타입은 Long" 이라는 뜻이다.
 *
 * (Express + MySQL 이라면: connection.query("INSERT INTO ...") 를 직접 쓰던 부분이
 *  이 인터페이스 하나로 대체된다고 보면 된다.)
 */
interface RecordingRepository : JpaRepository<Recording, Long> {
    // 함수 이름만 규칙대로 지으면 SQL 을 자동으로 만들어 준다.
    // findByVehicleId("robotaxi-007") → SELECT ... WHERE vehicle_id = 'robotaxi-007'
    fun findByVehicleId(vehicleId: String): List<Recording>
}
