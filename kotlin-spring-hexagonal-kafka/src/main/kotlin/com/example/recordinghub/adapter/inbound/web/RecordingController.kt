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
 * FastAPI 로 쓰면 대략 이렇다:
 *   router = APIRouter(prefix="/api/recordings")
 *   @router.post("", status_code=201)
 *   def register(req: RegisterRecordingRequest, use_case = Depends(get_register_use_case)): ...
 *
 * 컨트롤러는 "HTTP ↔ 유스케이스" 번역만 한다. 비즈니스 판단은 하지 않는다.
 * 생성자 파라미터로 받은 UseCase 들은 Spring 이 알아서 넣어준다 (FastAPI 의 Depends 와 같은 DI).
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
