package com.example.recordinghub.application.service

import com.example.recordinghub.domain.RecordingId

class RecordingNotFoundException(recordingId: RecordingId) :
    RuntimeException("녹화를 찾을 수 없습니다: $recordingId")
