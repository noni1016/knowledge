package com.example.recordingbasic

import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * HTTP 담당.   ← "어떤 주소로 요청이 오면 어떤 함수를 실행할지" 정하는 곳. 요청은 여기서 처음 들어온다.
 *
 *   @RestController                    : 이 클래스는 HTTP 요청을 받고, return 값을 JSON 으로 응답한다
 *   @RequestMapping("/api/recordings") : 아래 모든 주소 앞에 붙는 공통 경로
 *
 *   POST /api/recordings                   → register()
 *   GET  /api/recordings/{id}              → get()
 *   GET  /api/recordings                   → list()
 *   GET  /api/recordings?vehicleId=xxx     → list() (차량으로 걸러서)
 *
 * (Express 라면 router.post("/api/recordings", (req, res) => { ... }) 를 모아둔 파일)
 *
 * 컨트롤러는 "HTTP 요청 → 서비스 호출 → HTTP 응답" 번역만 한다. 실제 일은 서비스가 한다.
 */
@RestController
@RequestMapping("/api/recordings")
class RecordingController(
    private val recordingService: RecordingService, // Spring 이 자동으로 넣어준다
) {
    // @RequestBody : 요청 본문 JSON → RegisterRecordingRequest 객체로 자동 변환
    // @Valid       : DTO 에 적어둔 @NotBlank, @Min 규칙 검사. 어기면 이 함수는 실행도 안 되고 400 응답.
    // @ResponseStatus(CREATED) : 성공 시 200 대신 201 Created 응답
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun register(@Valid @RequestBody request: RegisterRecordingRequest): RecordingResponse {
        val saved = recordingService.register(request)
        return RecordingResponse.from(saved)
    }

    // @PathVariable : 주소의 {id} 자리 값을 꺼낸다. /api/recordings/3 → id = 3
    // ResponseEntity : 상태코드를 직접 고르고 싶을 때 쓰는 응답 상자. 있으면 200, 없으면 404.
    @GetMapping("/{id}")
    fun get(@PathVariable id: Long): ResponseEntity<RecordingResponse> {
        val recording = recordingService.get(id)
            ?: return ResponseEntity.notFound().build() // ?: 는 "왼쪽이 null 이면 오른쪽 실행"
        return ResponseEntity.ok(RecordingResponse.from(recording))
    }

    // @RequestParam : 주소 뒤의 ?vehicleId=xxx 값을 꺼낸다. 안 주면 null.
    @GetMapping
    fun list(@RequestParam(required = false) vehicleId: String?): List<RecordingResponse> =
        recordingService.list(vehicleId).map { RecordingResponse.from(it) }

    @DeleteMapping("/{id}")
    fun delete(@PathVariable id: Long): ResponseEntity<Void> =
        if (recordingService.delete(id)) ResponseEntity.noContent().build() // 204
        else ResponseEntity.notFound().build() //404

//    @PutMapping("/{id}")
//    fun update(@PathVariable id: Long, @Valid @RequestBody request: RegisterRecordingRequest): ResponseEntity<RecordingResponse>{
//        val updated = recordingService.update(id, request) ?: return ResponseEntity.notFound().build()
//        return ResponseEntity.ok(RecordingResponse.from(updated))
//    }

    @PutMapping("/{id}")
    fun update(@PathVariable id: Long, @Valid @RequestBody request: RegisterRecordingRequest): ResponseEntity<RecordingResponse>{
        val updated = recordingService.update(id, request) ?: return ResponseEntity.notFound().build()
        return ResponseEntity.ok(updated.toResponse())
    }
}
