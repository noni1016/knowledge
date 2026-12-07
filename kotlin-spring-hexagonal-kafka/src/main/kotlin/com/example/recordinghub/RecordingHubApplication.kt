package com.example.recordinghub

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

// 프로그램 시작점. ./gradlew bootRun 을 하면 이 main() 이 실행되고, 웹서버(8080 포트)가 뜬다.
// (Express 의 app.listen(8080) 이 들어 있는 index.js 에 해당)
// @SpringBootApplication 이 이 패키지(com.example.recordinghub) 아래를 전부 스캔해서
// @Component/@RestController/@Configuration 등을 찾아 자동으로 등록한다.
@SpringBootApplication
class RecordingHubApplication

fun main(args: Array<String>) {
    runApplication<RecordingHubApplication>(*args)
}
