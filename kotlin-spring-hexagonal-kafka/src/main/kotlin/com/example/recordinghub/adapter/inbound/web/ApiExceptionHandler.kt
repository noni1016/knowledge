package com.example.recordinghub.adapter.inbound.web

import com.example.recordinghub.application.service.RecordingNotFoundException
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

/**
 * 예외 → HTTP 응답 번역기. 어느 컨트롤러에서 예외가 나든 여기로 모여서 404/400/409 같은 응답으로 바뀐다.
 * (Express 의 에러 처리 미들웨어 app.use((err, req, res, next) => ...) 와 같은 역할)
 * 도메인/애플리케이션은 HTTP 상태코드를 모르고, 여기서만 404/400 으로 바꾼다.
 */
@RestControllerAdvice
class ApiExceptionHandler {

    @ExceptionHandler(RecordingNotFoundException::class)
    fun notFound(e: RecordingNotFoundException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.message ?: "not found")

    // 도메인의 require(...) 실패, 잘못된 UUID 형식 등
    @ExceptionHandler(IllegalArgumentException::class)
    fun badRequest(e: IllegalArgumentException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.message ?: "bad request")

    // 도메인의 check(...) 실패 (예: 이미 반려된 녹화를 다시 검증)
    @ExceptionHandler(IllegalStateException::class)
    fun conflict(e: IllegalStateException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.message ?: "conflict")
}
