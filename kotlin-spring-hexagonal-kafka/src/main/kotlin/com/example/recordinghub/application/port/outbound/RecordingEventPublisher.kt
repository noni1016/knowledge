package com.example.recordinghub.application.port.outbound

import com.example.recordinghub.domain.RecordingEvent

/** 도메인 이벤트를 바깥으로 내보내는 포트. 실제 구현은 Kafka 어댑터. */
interface RecordingEventPublisher {
    fun publish(event: RecordingEvent)
}
