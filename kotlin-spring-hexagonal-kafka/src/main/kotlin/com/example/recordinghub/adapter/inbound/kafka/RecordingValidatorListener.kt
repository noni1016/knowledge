package com.example.recordinghub.adapter.inbound.kafka

import com.example.recordinghub.adapter.kafka.contract.ConsumerGroups
import com.example.recordinghub.adapter.kafka.contract.KafkaTopics
import com.example.recordinghub.adapter.kafka.contract.RecordingRegisteredMessage
import com.example.recordinghub.application.port.inbound.ValidateRecordingUseCase
import com.example.recordinghub.domain.RecordingId
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.slf4j.LoggerFactory
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import tools.jackson.module.kotlin.readValue

/**
 * 인바운드 어댑터 (Kafka 버전).
 *
 * 웹 컨트롤러가 "HTTP 요청 → 유스케이스 호출" 이라면,
 * 이건 "Kafka 메시지 → 유스케이스 호출" 이다. 들어오는 입구만 다를 뿐 역할은 같다.
 *
 * 여기서 예외가 터지면 KafkaConfig 의 DefaultErrorHandler 가 몇 번 재시도하고,
 * 그래도 안 되면 recording.registered.dlt 토픽으로 옮긴다.
 */
@Component
class RecordingValidatorListener(
    private val validateRecordingUseCase: ValidateRecordingUseCase,
    private val objectMapper: ObjectMapper,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @KafkaListener(topics = [KafkaTopics.RECORDING_REGISTERED], groupId = ConsumerGroups.VALIDATOR)
    fun onRecordingRegistered(record: ConsumerRecord<String, String>) {
        log.info("[validator] partition={} offset={} key={}", record.partition(), record.offset(), record.key())
        val message = objectMapper.readValue<RecordingRegisteredMessage>(record.value())
        val result = validateRecordingUseCase.validate(RecordingId.from(message.recordingId))
        log.info("[validator] recording={} -> {}", result.id, result.status)
    }
}
