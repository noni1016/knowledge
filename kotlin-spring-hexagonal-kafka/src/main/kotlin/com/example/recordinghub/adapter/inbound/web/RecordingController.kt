package com.example.recordinghub.adapter.inbound.web

import com.example.recordinghub.application.port.inbound.GetRecordingQuery
import com.example.recordinghub.application.port.inbound.RegisterRecordingUseCase
import com.example.recordinghub.domain.RecordingId
import com.example.recordinghub.domain.RecordingStatus
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * 인바운드 어댑터 (HTTP 버전).
 *
 * 이 클래스가 하는 일: "POST /api/recordings 요청이 오면 이 함수를 실행해라" 같은 연결.
 *   @RequestMapping("/api/recordings") : 이 클래스의 모든 주소 앞에 붙는 공통 경로
 *   @PostMapping                       : POST /api/recordings 요청 → register() 실행
 *   @GetMapping("/{id}")               : GET /api/recordings/abc-123 → get("abc-123") 실행
 * (Express 로 치면 router.post("/api/recordings", (req, res) => ...) 를 모아둔 파일)
 *
 * 컨트롤러는 "HTTP ↔ 유스케이스" 번역만 한다. 비즈니스 판단은 하지 않는다.
 * 생성자 파라미터로 받은 UseCase 들은 직접 new 하지 않아도 Spring 이 알아서 넣어준다 (의존성 주입, docs/01 참고).
 */
@RestController
@RequestMapping("/api/recordings")
class RecordingController(
    private val registerRecordingUseCase: RegisterRecordingUseCase,
    private val getRecordingQuery: GetRecordingQuery,
) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun register(@Valid @RequestBody request: RegisterRecordingRequest): RecordingResponse =
        RecordingResponse.from(registerRecordingUseCase.register(request.toCommand()))

    @GetMapping("/{id}")
    fun get(@PathVariable id: String): RecordingResponse =
        RecordingResponse.from(getRecordingQuery.get(RecordingId.from(id)))

    @GetMapping
    fun list(@RequestParam(required = false) status: RecordingStatus?): List<RecordingResponse> =
        getRecordingQuery.list(status).map(RecordingResponse::from)
}
