package com.example.recordinghub.application.port.inbound

import com.example.recordinghub.domain.Recording
import com.example.recordinghub.domain.SensorType

/**
 * 인바운드 포트(= 유스케이스): "바깥에서 이 애플리케이션에게 시킬 수 있는 일" 목록.
 *
 * 웹 컨트롤러든, Kafka 리스너든, CLI 든 이 인터페이스만 보고 호출한다.
 * 그래서 호출하는 쪽은 구현(RecordingService)이 어떻게 생겼는지 몰라도 된다.
 */
interface RegisterRecordingUseCase {
    fun register(command: RegisterRecordingCommand): Recording
}

/** 유스케이스 입력값. 웹 요청 DTO(JSON 모양)와 일부러 분리해 둔다. */
data class RegisterRecordingCommand(
    val vehicleId: String,
    val sensorType: SensorType,
    val durationSeconds: Long,
    val sizeBytes: Long,
    val storageUri: String,
)
