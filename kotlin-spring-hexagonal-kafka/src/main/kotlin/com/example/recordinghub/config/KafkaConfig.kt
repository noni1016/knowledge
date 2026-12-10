package com.example.recordinghub.config

import com.example.recordinghub.adapter.kafka.contract.KafkaTopics
import org.apache.kafka.clients.admin.NewTopic
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.kafka.config.TopicBuilder

/**
 * Kafka 설정.
 *
 * NewTopic Bean 을 등록해두면 앱이 뜰 때 토픽이 없으면 자동으로 만든다.
 * 파티션 3개 = 나중에 이 토픽을 읽는 프로그램이 최대 3개까지 나눠서 병렬로 읽을 수 있다 (docs/06).
 */
@Configuration
class KafkaConfig {

    @Bean
    fun recordingRegisteredTopic(): NewTopic =
        TopicBuilder.name(KafkaTopics.RECORDING_REGISTERED).partitions(3).replicas(1).build()
}
