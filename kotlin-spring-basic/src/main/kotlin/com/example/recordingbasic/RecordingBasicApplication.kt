package com.example.recordingbasic

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

/**
 * 프로그램의 시작점. ./gradlew bootRun 을 하면 이 main() 이 실행된다.
 *
 * @SpringBootApplication 이 붙어 있으면 Spring 이 이 패키지(com.example.recordingbasic)와
 * 그 아래를 훑으면서 @RestController, @Service, Repository 같은 표시가 붙은 것들을 찾아
 * 객체를 하나씩 만들어 두고 서로 연결해 준다. 그래서 우리가 new 를 직접 쓸 일이 없다.
 */
@SpringBootApplication
class RecordingBasicApplication

fun main(args: Array<String>) {
    runApplication<RecordingBasicApplication>(*args)
}
