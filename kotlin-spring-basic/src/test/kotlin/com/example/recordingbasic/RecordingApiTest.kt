package com.example.recordingbasic

import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import tools.jackson.databind.ObjectMapper

/**
 * 진짜 앱을 통째로 띄우고(@SpringBootTest), 가짜 HTTP 요청(MockMvc)을 보내서 응답을 확인한다.
 * curl 로 손으로 하던 확인을 코드로 적어둔 것. ./gradlew test 로 실행.
 */
@SpringBootTest
@AutoConfigureMockMvc
class RecordingApiTest {

    @Autowired
    lateinit var mockMvc: MockMvc
    @Autowired
    lateinit var objectMapper: ObjectMapper

    private fun postRecording(vehicleId: String): Long {
        val body = """
            {"vehicleId":"$vehicleId","sensorType":"CAMERA",
             "durationSeconds":60,"sizeBytes":120000000,
             "storageUri":"s3://av-raw/2026-12-12/front.mp4"}
        """.trimIndent()
        val json = mockMvc.post("/api/recordings") {
            contentType = MediaType.APPLICATION_JSON
            content = body
        }.andExpect {
            status { isCreated() }
            jsonPath("$.vehicleId") { value(vehicleId) }
        }.andReturn().response.contentAsString
        return objectMapper.readTree(json).get("id").asLong()
    }

    @Test
    @DisplayName("POST 로 저장한 것을 GET 으로 다시 꺼낼 수 있다")
    fun postThenGet() {
        val id = postRecording("robotaxi-007")

        mockMvc.get("/api/recordings/$id").andExpect {
            status { isOk() }
            jsonPath("$.id") { value(id) }
            jsonPath("$.sensorType") { value("CAMERA") }
        }
    }

    @Test
    @DisplayName("목록 조회에서 vehicleId 로 걸러낼 수 있다")
    fun listByVehicle() {
        postRecording("robotaxi-100")
        postRecording("robotaxi-100")
        postRecording("robotaxi-200")

        mockMvc.get("/api/recordings?vehicleId=robotaxi-100").andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(2) }
        }
    }

    @Test
    @DisplayName("없는 id 를 조회하면 404")
    fun notFound() {
        mockMvc.get("/api/recordings/999999").andExpect { status { isNotFound() } }
    }

    @Test
    @DisplayName("vehicleId 가 비어 있으면 400")
    fun badRequest() {
        mockMvc.post("/api/recordings") {
            contentType = MediaType.APPLICATION_JSON
            content =
                """{"vehicleId":"","sensorType":"CAMERA","durationSeconds":1,"sizeBytes":1,"storageUri":"s3://x"}"""
        }.andExpect { status { isBadRequest() } }
    }

    @Test
    @DisplayName("등록 --> 삭제하면 204, 같은 id 를 다시 조회하면 404")
    fun postThenDelete() {
        val id = postRecording("robotaxi-300")

        // 삭제하면 204
        mockMvc.delete("/api/recordings/$id").andExpect { status { isNoContent() } }

        // 지워졌으니 다시 조회하면 404
        mockMvc.get("/api/recordings/$id").andExpect { status { isNotFound() } }
    }

    @Test
    @DisplayName("없는 id 를 삭제하면 404")
    fun deleteNotFound() {
        mockMvc.delete("/api/recordings/999999").andExpect {
            status { isNotFound() }
        }
    }

    @Test
    @DisplayName("PUT 으로 수정하면 값이 바뀌고, GET으로 다시 봐도 바뀌어 있다")
    fun putThenGet() {
        val id = postRecording("robotaxi-400")

        mockMvc.put("/api/recordings/$id") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"vehicleId":"robotaxi-401","sensorType":"LIDAR",
            "durationSeconds":90,"sizeBytes":2000,"storageUri":"s3://changed"}"""
        }.andExpect {
            status { isOk() }
            jsonPath("$.storageUri") { value("s3://changed") }
        }

        mockMvc.get("/api/recordings/$id").andExpect {
            jsonPath("$.vehicleId") { value("robotaxi-401") }
            jsonPath("$.sensorType") { value("LIDAR") }
            jsonPath("$.storageUri") { value("s3://changed") }
        }
    }
}
