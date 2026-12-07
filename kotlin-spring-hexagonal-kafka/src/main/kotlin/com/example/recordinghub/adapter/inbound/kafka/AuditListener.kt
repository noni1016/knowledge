package com.example.recordinghub.adapter.inbound.kafka

import com.example.recordinghub.adapter.kafka.contract.ConsumerGroups
import com.example.recordinghub.adapter.kafka.contract.KafkaTopics
import com.example.recordinghub.adapter.kafka.contract.RecordingRegisteredMessage
import com.example.recordinghub.adapter.kafka.contract.RecordingValidatedMessage
import com.example.recordinghub.application.port.inbound.AuditLogUseCase
import com.example.recordinghub.domain.RecordingId
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import tools.jackson.module.kotlin.readValue

/**
 * 두 토픽을 모두 구독해서 감사 로그를 남긴다.
 *
 * 핵심 포인트: groupId 가 RecordingValidatorListener 와 다르다.
 * Kafka 는 "컨슈머 그룹마다" 메시지를 한 번씩 전달하므로,
 * 같은 recording.registered 메시지를 validator 도 받고 audit 도 받는다.
 * 보내는 쪽(RecordingKafkaPublisher)은 누가 받는지 전혀 모른다. 받는 쪽을 늘려도 보내는 코드는 그대로다.
 */
@Component
class AuditListener(
    private val auditLogUseCase: AuditLogUseCase,
    private val objectMapper: ObjectMapper,
) {
    @KafkaListener(
        topics = [KafkaTopics.RECORDING_REGISTERED, KafkaTopics.RECORDING_VALIDATED],
        groupId = ConsumerGroups.AUDIT,
    )
    fun onEvent(record: ConsumerRecord<String, String>) {
        when (record.topic()) {
            KafkaTopics.RECORDING_REGISTERED -> {
                val m = objectMapper.readValue<RecordingRegisteredMessage>(record.value())
                auditLogUseCase.record("RecordingRegistered", RecordingId.from(m.recordingId), "vehicle=${m.vehicleId}, sensor=${m.sensorType}")
            }
            KafkaTopics.RECORDING_VALIDATED -> {
                val m = objectMapper.readValue<RecordingValidatedMessage>(record.value())
                val detail = if (m.passed) "passed" else "rejected: ${m.reasons.joinToString("; ")}"
                auditLogUseCase.record("RecordingValidated", RecordingId.from(m.recordingId), detail)
            }
        }
    }
}
