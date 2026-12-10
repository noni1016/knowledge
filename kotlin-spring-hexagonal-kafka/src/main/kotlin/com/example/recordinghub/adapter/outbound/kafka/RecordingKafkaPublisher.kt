package com.example.recordinghub.adapter.outbound.kafka

import com.example.recordinghub.adapter.kafka.contract.KafkaTopics
import com.example.recordinghub.adapter.kafka.contract.RecordingRegisteredMessage
import com.example.recordinghub.application.port.outbound.RecordingEventPublisher
import com.example.recordinghub.domain.RecordingRegistered
import org.slf4j.LoggerFactory
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import java.util.concurrent.TimeUnit

/**
 * 아웃바운드 어댑터: RecordingEventPublisher 포트를 Kafka 로 구현한다.
 *
 * - 메시지 key = recordingId.
 *   Kafka 는 같은 key 를 항상 같은 파티션에 넣는다. 파티션 안에서는 순서가 보장된다.
 * - value = JSON 문자열. (KafkaTemplate<String, String>)
 */
@Component
class RecordingKafkaPublisher(
    private val kafkaTemplate: KafkaTemplate<String, String>,
    private val objectMapper: ObjectMapper,
) : RecordingEventPublisher {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun publish(event: RecordingRegistered) {
        // 1) 도메인 이벤트 → 메시지 모양으로 바꾸기
        val message = RecordingRegisteredMessage(
            recordingId = event.recordingId.toString(),
            vehicleId = event.vehicleId,
            sensorType = event.sensorType.name,
            storageUri = event.storageUri,
            occurredAt = event.occurredAt.toString(),
        )
        // 2) JSON 글자로 바꾸기
        val key = event.recordingId.toString()
        val json = objectMapper.writeValueAsString(message)

        // 3) Kafka 로 보내기. send() 는 비동기(CompletableFuture)라 원래는 바로 리턴한다.
        //    학습용이라 결과를 기다려서, Kafka 가 꺼져 있으면 요청이 에러로 끝나게 했다.
        val result = kafkaTemplate.send(KafkaTopics.RECORDING_REGISTERED, key, json).get(10, TimeUnit.SECONDS)
        log.info(
            "published topic={} partition={} offset={} key={}",
            KafkaTopics.RECORDING_REGISTERED, result.recordMetadata.partition(), result.recordMetadata.offset(), key,
        )
    }
}
