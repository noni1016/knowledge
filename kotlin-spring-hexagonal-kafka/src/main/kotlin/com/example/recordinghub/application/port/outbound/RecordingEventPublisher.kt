package com.example.recordinghub.application.port.outbound

import com.example.recordinghub.domain.RecordingRegistered

/** "녹화가 등록됐다"는 이벤트를 바깥으로 알리는 포트. 실제 구현은 Kafka 어댑터. */
interface RecordingEventPublisher {
    fun publish(event: RecordingRegistered)
}
