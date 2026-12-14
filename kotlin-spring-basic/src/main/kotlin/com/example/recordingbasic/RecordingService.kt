package com.example.recordingbasic

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * 비즈니스 로직 담당.   ← "무엇을, 어떤 순서로 할지" 정하는 곳.
 *
 * 컨트롤러(HTTP)와 레포지토리(DB) 사이에 있다.
 * 지금은 하는 일이 거의 없어서 "그냥 레포지토리를 부르기만 하는데 왜 있지?" 싶을 수 있다.
 * 기능이 늘어나면(예: 저장하고 나서 알림 보내기, 중복 검사하기) 그런 코드가 전부 여기로 온다.
 * 컨트롤러는 HTTP 만, 레포지토리는 DB 만 신경 쓰게 하려고 중간 층을 둔다.
 *
 * @Service : "이 클래스 객체를 Spring 이 하나 만들어서 관리해 줘" 라는 표시.
 * 생성자의 recordingRepository 는 우리가 넣지 않아도 Spring 이 자동으로 넣어준다 (의존성 주입).
 */
@Service
class RecordingService(
    private val recordingRepository: RecordingRepository,
) {
    /** 새 녹화를 저장하고, 번호(id)가 붙은 결과를 돌려준다. */
    @Transactional // 이 함수 안의 DB 작업은 "전부 성공 or 전부 취소"
    fun register(request: RegisterRecordingRequest): Recording {
        val recording = Recording(
            vehicleId = request.vehicleId,
            sensorType = request.sensorType,
            durationSeconds = request.durationSeconds,
            sizeBytes = request.sizeBytes,
            storageUri = request.storageUri,
        )
        return recordingRepository.save(recording)
    }

    /** id 로 하나 찾기. 없으면 null. (Kotlin 에서 타입 뒤의 ? 는 "null 일 수 있음") */
    @Transactional(readOnly = true)
    fun get(id: Long): Recording? = recordingRepository.findById(id).orElse(null)

    /** 전체 목록. vehicleId 를 주면 그 차량 것만. */
    @Transactional(readOnly = true)
    fun list(vehicleId: String?): List<Recording> =
        if (vehicleId == null) recordingRepository.findAll()
        else recordingRepository.findByVehicleId(vehicleId)

    @Transactional
    fun delete(id: Long): Boolean {
        if (!recordingRepository.existsById(id)) return false
        recordingRepository.deleteById(id)
        return true
    }

    @Transactional
    fun update(id: Long, request: RegisterRecordingRequest): Recording? {
        val recording = recordingRepository.findById(id).orElse(null) ?: return null
        recording.vehicleId = request.vehicleId
        recording.sensorType = request.sensorType
        recording.durationSeconds = request.durationSeconds
        recording.sizeBytes = request.sizeBytes
        recording.storageUri = request.storageUri
        return recording
    }
}
