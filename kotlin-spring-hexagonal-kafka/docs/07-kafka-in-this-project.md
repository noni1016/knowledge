# 07. 이 프로젝트의 Kafka 코드

## 1. 메시지 계약 (`adapter/kafka/contract/KafkaContract.kt`)

```kotlin
object KafkaTopics { const val RECORDING_REGISTERED = "recording.registered"; ... }
object ConsumerGroups { const val VALIDATOR = "recording-validator"; const val AUDIT = "recording-audit" }
data class RecordingRegisteredMessage(val recordingId: String, val vehicleId: String, ...)
```

- 도메인 이벤트를 그대로 직렬화하지 않고 **메시지 전용 클래스**를 둡니다. 메시지는 다른 팀/서비스가 읽는
  공개 API 라서, 도메인 리팩터링이 다른 서비스를 깨뜨리면 안 되기 때문입니다.
- 실무에서는 이 계약을 Avro/Protobuf 스키마 + Schema Registry 로 관리하는 경우가 많습니다.

## 2. 프로듀서 (`adapter/outbound/kafka/RecordingKafkaPublisher.kt`)

```kotlin
@Component
class RecordingKafkaPublisher(
    private val kafkaTemplate: KafkaTemplate<String, String>,
    private val objectMapper: ObjectMapper,
) : RecordingEventPublisher {
    override fun publish(event: RecordingEvent) {
        val (topic, payload) = when (event) { ... }      // 도메인 이벤트 → 메시지
        kafkaTemplate.send(topic, key, json).get(10, TimeUnit.SECONDS)   // key = recordingId
    }
}
```

- `KafkaTemplate` 은 Spring Boot 가 `application.yml` 의 `spring.kafka.*` 를 보고 자동으로 만들어 줍니다.
- key 는 `recordingId` → 같은 녹화의 `registered` 와 `validated` 가 같은 파티션에 순서대로 들어갑니다.
- `send()` 는 비동기라 원래는 바로 리턴합니다. 학습용으로 `.get()` 으로 결과를 기다려서,
  Kafka 가 꺼져 있으면 HTTP 요청이 에러로 끝나도록 했습니다 (`max.block.ms: 5000` 으로 최대 5초).

## 3. 컨슈머 (`adapter/inbound/kafka/`)

```kotlin
@KafkaListener(topics = [KafkaTopics.RECORDING_REGISTERED], groupId = ConsumerGroups.VALIDATOR)
fun onRecordingRegistered(record: ConsumerRecord<String, String>) {
    val message = objectMapper.readValue<RecordingRegisteredMessage>(record.value())
    validateRecordingUseCase.validate(RecordingId.from(message.recordingId))
}
```

- 컨트롤러와 똑같은 모양입니다: **입력을 번역 → 유스케이스 호출**. 입구가 HTTP 냐 Kafka 냐만 다릅니다.
- 메서드가 예외 없이 끝나면 Spring Kafka 가 오프셋을 커밋합니다 ("처리 완료").
- `AuditListener` 는 두 토픽을 구독하고 그룹이 다릅니다. 그래서 validator 와 **같은 메시지를 따로** 받습니다.

## 4. 실패 처리: 재시도와 DLT (`config/KafkaConfig.kt`)

메시지 하나가 계속 실패하면 어떻게 될까요? 아무 설정이 없으면 컨슈머는 그 메시지를 계속 재시도하느라
**뒤에 있는 정상 메시지까지 전부 막힙니다** (poison pill 문제).

```kotlin
@Bean
fun kafkaErrorHandler(kafkaTemplate: KafkaTemplate<String, String>): DefaultErrorHandler {
    val recoverer = DeadLetterPublishingRecoverer(kafkaTemplate) { record, _ ->
        TopicPartition(record.topic() + ".dlt", 0)
    }
    return DefaultErrorHandler(recoverer, FixedBackOff(1_000L, 2L)).apply {
        addNotRetryableExceptions(JacksonException::class.java, IllegalArgumentException::class.java)
    }
}
```

1. 리스너에서 예외 발생 → 1초 쉬고 최대 2번 더 시도
2. 그래도 실패 → 원본 메시지를 `recording.registered.dlt` 로 복사하고 원래 토픽의 오프셋은 넘어감
3. JSON 파싱 실패 / 잘못된 UUID 는 몇 번을 해도 실패하니 **재시도 없이 바로** DLT 로

Spring Boot 는 `CommonErrorHandler` 타입 Bean 이 있으면 모든 `@KafkaListener` 에 자동으로 붙여줍니다.

직접 해보기:

```bash
# 깨진 JSON 을 일부러 넣기
docker exec -i recordinghub-kafka /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server localhost:9092 \
  --topic recording.registered --property parse.key=true --property key.separator=: <<< 'broken-1:{oops'

# DLT 확인 → 같은 메시지가 2개 보인다. 왜일까? (힌트: 컨슈머 그룹이 2개)
docker exec recordinghub-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 \
  --topic recording.registered.dlt --from-beginning --property print.key=true --timeout-ms 5000
```

앱 로그에는 `DLT 로 이동: topic=recording.registered ...` 가 두 줄(validator, audit) 찍힙니다.
DLT 에 쌓인 메시지는 원인을 고친 뒤 원래 토픽으로 다시 넣어 재처리하는 게 일반적입니다.

## 5. docker-compose 의 리스너 설정 (가장 많이 막히는 곳)

```yaml
KAFKA_LISTENERS: HOST://0.0.0.0:9092,DOCKER://0.0.0.0:29092,CONTROLLER://0.0.0.0:9093
KAFKA_ADVERTISED_LISTENERS: HOST://localhost:9092,DOCKER://kafka:29092
```

Kafka 클라이언트는 처음 접속한 뒤 브로커에게 "앞으로 어디로 접속하면 돼?"를 물어보고,
브로커가 알려준 주소(**advertised listener**)로 다시 접속합니다.

- 내 PC 에서 도는 Spring 앱 → `localhost:9092` 로 접속 → `localhost:9092` 를 안내받음 ✅
- 컨테이너 안의 kafka-ui → `kafka:29092` 로 접속 → `kafka:29092` 를 안내받음 ✅

리스너를 하나만 두면 둘 중 한쪽이 "접속은 되는데 메시지가 안 오는" 상태가 됩니다.
나중에 앱도 컨테이너로 옮기면 `SPRING_KAFKA_BOOTSTRAP_SERVERS=kafka:29092` 로 바꿔야 합니다.

## 6. 아직 남아 있는 문제: 이중 쓰기 (dual write)

`RecordingService.register()` 는 ① DB 저장 ② Kafka 발행 을 순서대로 합니다.
①과 ② 사이에 앱이 죽으면 DB 에는 있는데 이벤트는 영원히 안 나갑니다. 둘을 하나의 트랜잭션으로 묶을 수는 없습니다.

대표적인 해결책이 **Transactional Outbox 패턴**입니다.

1. 녹화 저장과 같은 DB 트랜잭션 안에서 `outbox` 테이블에 이벤트 행을 INSERT
2. 별도 스케줄러(또는 Debezium 같은 CDC)가 outbox 를 읽어 Kafka 로 발행하고 표시

헥사고날 구조 덕분에 이걸 도입해도 **`RecordingEventPublisher` 의 구현만 바꾸면** 됩니다.
서비스 코드는 그대로입니다. 09번 실습 과제의 마지막 문제입니다.

## 기억이 흐릿할 때 다시 볼 것

- 리스너 = Kafka 용 컨트롤러. 번역하고 유스케이스 호출.
- 예외 없이 끝나야 오프셋이 커밋된다.
- 재시도해도 소용없는 에러는 바로 DLT 로.
- 컨테이너 안/밖에서 접속 주소가 다르다 → advertised listener 2개.
