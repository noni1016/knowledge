package com.example.recordinghub.config

import com.example.recordinghub.adapter.kafka.contract.KafkaTopics
import org.apache.kafka.clients.admin.NewTopic
import org.apache.kafka.common.TopicPartition
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.kafka.config.TopicBuilder
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer
import org.springframework.kafka.listener.DefaultErrorHandler
import org.springframework.util.backoff.FixedBackOff
import tools.jackson.core.JacksonException

/**
 * Kafka 관련 설정.
 *
 * 1) NewTopic 빈을 등록해두면 앱이 뜰 때 토픽이 없으면 자동으로 만든다.
 *    파티션 3개 = 같은 컨슈머 그룹 안에서 최대 3개 인스턴스가 나눠서 병렬 처리 가능.
 * 2) DefaultErrorHandler: 리스너에서 예외가 나면 1초 간격으로 2번 더 시도하고,
 *    그래도 실패하면 DeadLetterPublishingRecoverer 가 "<원래토픽>.dlt" 로 옮긴다.
 *    → 독이 든 메시지(poison pill) 하나 때문에 컨슈머가 영원히 막히는 걸 방지.
 *    Spring Boot 가 이 CommonErrorHandler 빈을 찾아서 모든 @KafkaListener 에 자동 적용한다.
 */
@Configuration
class KafkaConfig {

    private val log = LoggerFactory.getLogger(javaClass)

    @Bean
    fun recordingRegisteredTopic(): NewTopic = TopicBuilder.name(KafkaTopics.RECORDING_REGISTERED).partitions(3).replicas(1).build()

    @Bean
    fun recordingValidatedTopic(): NewTopic = TopicBuilder.name(KafkaTopics.RECORDING_VALIDATED).partitions(3).replicas(1).build()

    @Bean
    fun recordingRegisteredDlt(): NewTopic =
        TopicBuilder.name(KafkaTopics.RECORDING_REGISTERED + KafkaTopics.DLT_SUFFIX).partitions(1).replicas(1).build()

    @Bean
    fun recordingValidatedDlt(): NewTopic =
        TopicBuilder.name(KafkaTopics.RECORDING_VALIDATED + KafkaTopics.DLT_SUFFIX).partitions(1).replicas(1).build()

    @Bean
    fun kafkaErrorHandler(kafkaTemplate: KafkaTemplate<String, String>): DefaultErrorHandler {
        val recoverer = DeadLetterPublishingRecoverer(kafkaTemplate) { record, exception ->
            log.warn("DLT 로 이동: topic={} offset={} 원인={}", record.topic(), record.offset(), (exception.cause ?: exception).message)
            TopicPartition(record.topic() + KafkaTopics.DLT_SUFFIX, 0)
        }
        return DefaultErrorHandler(recoverer, FixedBackOff(1_000L, 2L)).apply {
            // JSON 이 깨졌거나 UUID 형식이 틀린 건 재시도해도 소용없으니 바로 DLT 로 보낸다.
            addNotRetryableExceptions(JacksonException::class.java, IllegalArgumentException::class.java)
        }
    }
}
