package com.example.recordinghub.integration

import com.example.recordinghub.adapter.kafka.contract.KafkaTopics
import org.apache.kafka.clients.consumer.ConsumerConfig
import org.apache.kafka.clients.consumer.KafkaConsumer
import org.apache.kafka.common.serialization.StringDeserializer
import org.awaitility.kotlin.await
import org.awaitility.kotlin.untilAsserted
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.kafka.test.EmbeddedKafkaBroker
import org.springframework.kafka.test.context.EmbeddedKafka
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import tools.jackson.databind.ObjectMapper
import java.time.Duration
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * 끝-to-끝 테스트: 진짜 Spring 앱을 띄우고, Kafka 는 테스트용 내장 브로커(@EmbeddedKafka),
 * DB 는 H2 메모리 DB 를 쓴다. docker 없이 `./gradlew test` 만으로 전체 흐름을 확인한다.
 *
 *   POST /api/recordings ─▶ DB 저장 ─▶ Kafka recording.registered 에 메시지 1개
 *   GET  /api/recordings/{id} ─▶ DB 에서 조회
 */
@SpringBootTest
@AutoConfigureMockMvc
@EmbeddedKafka(partitions = 3, bootstrapServersProperty = "spring.kafka.bootstrap-servers")
class RecordingFlowIntegrationTest {

    @Autowired lateinit var mockMvc: MockMvc
    @Autowired lateinit var objectMapper: ObjectMapper
    @Autowired lateinit var broker: EmbeddedKafkaBroker

    private val body = """
        {"vehicleId":"robotaxi-007","sensorType":"CAMERA",
         "durationSeconds":60,"sizeBytes":120000000,
         "storageUri":"s3://av-raw/2026-12-04/front.mp4"}
    """.trimIndent()

    private fun register(): String {
        val response = mockMvc.post("/api/recordings") {
            contentType = MediaType.APPLICATION_JSON
            content = body
        }.andExpect {
            status { isCreated() }
            jsonPath("$.vehicleId") { value("robotaxi-007") }
        }.andReturn().response.contentAsString
        return objectMapper.readTree(response).get("id").asString()
    }

    @Test
    @DisplayName("POST 로 등록하면 GET 으로 같은 내용을 조회할 수 있다")
    fun postThenGet() {
        val id = register()

        mockMvc.get("/api/recordings/$id").andExpect {
            status { isOk() }
            jsonPath("$.id") { value(id) }
            jsonPath("$.sensorType") { value("CAMERA") }
        }
        mockMvc.get("/api/recordings").andExpect {
            status { isOk() }
            jsonPath("$[?(@.id == '$id')]") { exists() }
        }
    }

    @Test
    @DisplayName("POST 로 등록하면 Kafka 토픽에 key=recordingId 인 메시지가 써진다")
    fun postWritesToKafka() {
        val id = register()

        val props = mapOf<String, Any>(
            ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG to broker.brokersAsString,
            ConsumerConfig.GROUP_ID_CONFIG to "test-checker-${UUID.randomUUID()}",
            ConsumerConfig.AUTO_OFFSET_RESET_CONFIG to "earliest",
            ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG to StringDeserializer::class.java,
            ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG to StringDeserializer::class.java,
        )
        KafkaConsumer<String, String>(props).use { consumer ->
            consumer.subscribe(listOf(KafkaTopics.RECORDING_REGISTERED))
            val seen = mutableMapOf<String, String>()
            await.atMost(Duration.ofSeconds(20)) untilAsserted {
                consumer.poll(Duration.ofMillis(500)).forEach { seen[it.key()] = it.value() }
                val json = assertNotNull(seen[id], "토픽에서 key=$id 메시지를 찾지 못함")
                assertEquals("robotaxi-007", objectMapper.readTree(json).get("vehicleId").asString())
            }
        }
    }

    @Test
    @DisplayName("입력값이 잘못되면 400 을 돌려준다")
    fun invalidRequest() {
        mockMvc.post("/api/recordings") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"vehicleId":"","sensorType":"CAMERA","durationSeconds":-1,"sizeBytes":0,"storageUri":"s3://a"}"""
        }.andExpect { status { isBadRequest() } }
    }

    @Test
    @DisplayName("없는 녹화를 조회하면 404 를 돌려준다")
    fun notFound() {
        mockMvc.get("/api/recordings/${UUID.randomUUID()}").andExpect { status { isNotFound() } }
    }
}
