package com.example.recordinghub.adapter.outbound.kafka

import com.example.recordinghub.adapter.kafka.contract.KafkaTopics
import com.example.recordinghub.adapter.kafka.contract.RecordingRegisteredMessage
import com.example.recordinghub.adapter.kafka.contract.RecordingValidatedMessage
import com.example.recordinghub.application.port.outbound.RecordingEventPublisher
import com.example.recordinghub.domain.RecordingEvent
import com.example.recordinghub.domain.RecordingRegistered
import com.example.recordinghub.domain.RecordingValidated
import org.slf4j.LoggerFactory
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import java.util.concurrent.TimeUnit

/**
 * 아웃바운드 어댑터: RecordingEventPublisher 포트를 Kafka 로 구현한다.
 *
 * - 메시지 key = recordingId.
 *   Kafka 는 같은 key 를 항상 같은 파티션에 넣는다. 파티션 안에서는 순서가 보장되므로
 *   "한 녹화에 대한 이벤트들"은 순서대로 처리된다.
 * - value = JSON 문자열. (KafkaTemplate<String, String>)
 */
@Component
class RecordingKafkaPublisher(
    private val kafkaTemplate: KafkaTemplate<String, String>,
    private val objectMapper: ObjectMapper,
) : RecordingEventPublisher {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun publish(event: RecordingEvent) {
        val (topic, payload) = when (event) {
            is RecordingRegistered -> KafkaTopics.RECORDING_REGISTERED to RecordingRegisteredMessage(
                recordingId = event.recordingId.toString(),
                vehicleId = event.vehicleId,
                sensorType = event.sensorType.name,
                occurredAt = event.occurredAt.toString(),
            )
            is RecordingValidated -> KafkaTopics.RECORDING_VALIDATED to RecordingValidatedMessage(
                recordingId = event.recordingId.toString(),
                passed = event.passed,
                reasons = event.reasons,
                occurredAt = event.occurredAt.toString(),
            )
        }
        val key = event.recordingId.toString()
        val json = objectMapper.writeValueAsString(payload)

        // send() 는 비동기(CompletableFuture)다. 학습용이라 결과를 기다려서 실패를 바로 드러나게 했다.
        // 실무에서는 콜백으로 처리하거나 Outbox 패턴을 쓴다 (docs/07 참고).
        val result = kafkaTemplate.send(topic, key, json).get(10, TimeUnit.SECONDS)
        log.info(
            "published topic={} partition={} offset={} key={}",
            topic, result.recordMetadata.partition(), result.recordMetadata.offset(), key,
        )
    }
}
