package com.example.recordinghub.application.port.inbound

import com.example.recordinghub.domain.Recording
import com.example.recordinghub.domain.RecordingId

/** 등록된 녹화의 품질을 검사한다. Kafka 컨슈머(RecordingValidatorListener)가 호출한다. */
interface ValidateRecordingUseCase {
    fun validate(recordingId: RecordingId): Recording
}
