package com.example.recordinghub.domain

/**
 * 녹화 데이터의 상태 흐름.
 *
 *   REGISTERED ──(품질 검사 통과)──▶ VALIDATED
 *        └──────(품질 검사 실패)──▶ REJECTED
 */
enum class RecordingStatus {
    REGISTERED,
    VALIDATED,
    REJECTED,
}
