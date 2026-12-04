package com.example.recordinghub.application.port.inbound

import com.example.recordinghub.domain.Recording
import com.example.recordinghub.domain.RecordingId
import com.example.recordinghub.domain.RecordingStatus

/** 조회 전용 포트. 상태를 바꾸는 유스케이스와 나눠두면 읽기/쓰기 책임이 분명해진다(CQRS 의 아주 작은 버전). */
interface GetRecordingQuery {
    fun get(recordingId: RecordingId): Recording
    fun list(status: RecordingStatus? = null): List<Recording>
}
