package com.example.recordinghub.config

import com.example.recordinghub.application.port.outbound.AuditLogStore
import com.example.recordinghub.application.port.outbound.RecordingEventPublisher
import com.example.recordinghub.application.port.outbound.RecordingStore
import com.example.recordinghub.application.service.AuditLogService
import com.example.recordinghub.application.service.RecordingService
import com.example.recordinghub.domain.QualityPolicy
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock

/**
 * "조립" 담당. 애플리케이션 서비스와 도메인 객체는 Spring 을 모르니까, 여기서 대신 Spring 에 등록한다.
 *
 * FastAPI 로 치면 이런 의존성 함수들을 모아둔 곳이다:
 *   def get_recording_service(store = Depends(get_store), publisher = Depends(get_publisher)):
 *       return RecordingService(store, publisher, QualityPolicy(), Clock.systemUTC())
 *
 * 파라미터 타입이 포트(인터페이스)라는 점이 중요하다.
 * Spring 이 "RecordingStore 를 구현한 빈"을 찾아서(=RecordingPersistenceAdapter) 넣어준다.
 */
@Configuration
class ApplicationConfig {

    @Bean
    fun clock(): Clock = Clock.systemUTC()

    @Bean
    fun qualityPolicy(): QualityPolicy = QualityPolicy()

    @Bean
    fun recordingService(
        recordingStore: RecordingStore,
        recordingEventPublisher: RecordingEventPublisher,
        qualityPolicy: QualityPolicy,
        clock: Clock,
    ): RecordingService = RecordingService(recordingStore, recordingEventPublisher, qualityPolicy, clock)

    @Bean
    fun auditLogService(auditLogStore: AuditLogStore, clock: Clock): AuditLogService =
        AuditLogService(auditLogStore, clock)
}
