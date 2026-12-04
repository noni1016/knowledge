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
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.kafka.test.EmbeddedKafkaBroker
import org.springframework.kafka.test.context.EmbeddedKafka
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.time.Duration
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 끝-to-끝 테스트: 진짜 Spring 앱을 띄우고, Kafka 는 테스트용 내장 브로커(@EmbeddedKafka),
 * DB 는 H2 메모리 DB 를 쓴다. docker 없이 `./gradlew test` 만으로 전체 흐름을 확인한다.
 *
 *   HTTP POST ─▶ DB 저장 ─▶ recording.registered ─▶ validator 컨슈머 ─▶ 상태 변경
 *                                         └──────▶ audit 컨슈머 ─▶ 감사 로그
 */
@SpringBootTest
@AutoConfigureMockMvc
@EmbeddedKafka(partitions = 3, bootstrapServersProperty = "spring.kafka.bootstrap-servers")
class RecordingFlowIntegrationTest {

    @Autowired lateinit var mockMvc: MockMvc
    @Autowired lateinit var objectMapper: ObjectMapper
    @Autowired lateinit var kafkaTemplate: KafkaTemplate<String, String>
    @Autowired lateinit var broker: EmbeddedKafkaBroker

    private fun register(durationSeconds: Long, sizeBytes: Long): String {
        val body = """
            {"vehicleId":"robotaxi-007","sensorType":"CAMERA",
             "durationSeconds":$durationSeconds,"sizeBytes":$sizeBytes,
             "storageUri":"s3://av-raw/2026-12-04/front.mp4"}
        """.trimIndent()
        val response = mockMvc.post("/api/recordings") {
            contentType = MediaType.APPLICATION_JSON
            content = body
        }.andExpect {
            status { isCreated() }
            jsonPath("$.status") { value("REGISTERED") }
        }.andReturn().response.contentAsString
        return objectMapper.readTree(response).get("id").asString()
    }

    private fun getJson(url: String): JsonNode =
        objectMapper.readTree(mockMvc.get(url).andExpect { status { isOk() } }.andReturn().response.contentAsString)

    @Test
    @DisplayName("정상 녹화를 등록하면 Kafka 를 거쳐 VALIDATED 가 되고 감사 로그가 2건 남는다")
    fun happyPath() {
        val id = register(durationSeconds = 60, sizeBytes = 120_000_000)

        await.atMost(Duration.ofSeconds(20)) untilAsserted {
            assertEquals("VALIDATED", getJson("/api/recordings/$id").get("status").asString())
        }
        await.atMost(Duration.ofSeconds(20)) untilAsserted {
            val logs = getJson("/api/audit-logs?limit=200").filter { it.get("recordingId").asString() == id }
            assertEquals(setOf("RecordingRegistered", "RecordingValidated"), logs.map { it.get("eventType").asString() }.toSet())
        }
    }

    @Test
    @DisplayName("품질 기준에 못 미치는 녹화는 REJECTED 가 되고 사유가 남는다")
    fun rejectedPath() {
        val id = register(durationSeconds = 3, sizeBytes = 100)

        await.atMost(Duration.ofSeconds(20)) untilAsserted {
            val recording = getJson("/api/recordings/$id")
            assertEquals("REJECTED", recording.get("status").asString())
            assertTrue(recording.get("rejectReasons").size() > 0)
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

    @Test
    @DisplayName("깨진 메시지(poison pill)는 재시도 없이 DLT 토픽으로 옮겨진다")
    fun poisonMessageGoesToDlt() {
        val dltTopic = KafkaTopics.RECORDING_REGISTERED + KafkaTopics.DLT_SUFFIX
        val key = "poison-${UUID.randomUUID()}"

        kafkaTemplate.send(KafkaTopics.RECORDING_REGISTERED, key, "{ this is not json").get()

        val props = mapOf<String, Any>(
            ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG to broker.brokersAsString,
            ConsumerConfig.GROUP_ID_CONFIG to "dlt-checker-${UUID.randomUUID()}",
            ConsumerConfig.AUTO_OFFSET_RESET_CONFIG to "earliest",
            ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG to StringDeserializer::class.java,
            ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG to StringDeserializer::class.java,
        )
        KafkaConsumer<String, String>(props).use { consumer ->
            consumer.subscribe(listOf(dltTopic))
            val seenKeys = mutableListOf<String>()
            await.atMost(Duration.ofSeconds(30)) untilAsserted {
                consumer.poll(Duration.ofMillis(500)).forEach { seenKeys += it.key() }
                assertTrue(key in seenKeys, "DLT 에서 $key 를 찾지 못함: $seenKeys")
            }
        }
    }
}
