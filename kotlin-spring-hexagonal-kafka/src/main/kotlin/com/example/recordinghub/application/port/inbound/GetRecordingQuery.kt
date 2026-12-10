package com.example.recordinghub.application.port.inbound

import com.example.recordinghub.domain.Recording
import com.example.recordinghub.domain.RecordingId

/** 조회 전용 포트. GET 요청을 처리하는 컨트롤러가 이걸 부른다. */
interface GetRecordingQuery {
    fun get(recordingId: RecordingId): Recording
    fun list(): List<Recording>
}
