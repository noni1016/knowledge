package com.example.recordinghub

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

// FastAPI의 `app = FastAPI()` + `uvicorn main:app` 에 해당하는 진입점.
// @SpringBootApplication 이 이 패키지(com.example.recordinghub) 아래를 전부 스캔해서
// @Component/@RestController/@Configuration 등을 찾아 자동으로 등록한다.
@SpringBootApplication
class RecordingHubApplication

fun main(args: Array<String>) {
    runApplication<RecordingHubApplication>(*args)
}
