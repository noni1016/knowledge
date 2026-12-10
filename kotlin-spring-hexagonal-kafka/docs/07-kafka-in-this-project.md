# 07. 이 프로젝트의 Kafka 코드

이 프로젝트에서 Kafka 는 **쓰기만** 합니다. 녹화가 등록되면 `recording.registered` 토픽에 메시지 1개를 씁니다.
이 메시지를 읽는 건 이 서버가 아니라, 나중에 붙을 다른 프로그램(예: 학습 데이터 파이프라인)의 일입니다 (06번 0절).

관련 파일은 3개입니다.

| 파일 | 역할 |
|---|---|
| `adapter/kafka/contract/KafkaContract.kt` | 토픽 이름과 메시지(JSON) 모양 |
| `adapter/outbound/kafka/RecordingKafkaPublisher.kt` | 실제로 Kafka 에 쓰는 코드 |
| `config/KafkaConfig.kt` | 앱 시작 시 토픽 만들기 |

그리고 Kafka 접속 주소는 `application.yml` 의 `spring.kafka.bootstrap-servers: localhost:9092` 에 있습니다.

## 1. 메시지 계약 (`KafkaContract.kt`)

```kotlin
object KafkaTopics {
    const val RECORDING_REGISTERED = "recording.registered"
}

data class RecordingRegisteredMessage(
    val recordingId: String,
    val vehicleId: String,
    val sensorType: String,
    val storageUri: String,
    val occurredAt: String,
)
```

Kafka 에 실제로 들어가는 글자는 이런 JSON 입니다.

```json
{"recordingId":"132a020a-...","vehicleId":"robotaxi-001","sensorType":"CAMERA","storageUri":"s3://av-raw/.../front.mp4","occurredAt":"2026-12-10T11:02:34.190Z"}
```

도메인 이벤트(`RecordingRegistered`)를 그대로 JSON 으로 만들지 않고 메시지 전용 클래스를 따로 둔 이유:
이 메시지는 **다른 프로그램이 읽는 공개된 약속**입니다. 도메인 코드를 고칠 때마다 메시지 모양이 바뀌면 읽는 쪽이 깨집니다.
REST API 응답을 위해 `RecordingResponse` 를 따로 둔 것과 같은 이유입니다.

## 2. 쓰는 코드 (`RecordingKafkaPublisher.kt`)

```kotlin
@Component
class RecordingKafkaPublisher(
    private val kafkaTemplate: KafkaTemplate<String, String>,
    private val objectMapper: ObjectMapper,
) : RecordingEventPublisher {

    override fun publish(event: RecordingRegistered) {
        val message = RecordingRegisteredMessage(...)            // 1) 도메인 이벤트 → 메시지 모양
        val key = event.recordingId.toString()
        val json = objectMapper.writeValueAsString(message)      // 2) 객체 → JSON 글자
        kafkaTemplate.send(KafkaTopics.RECORDING_REGISTERED, key, json)   // 3) 토픽에 쓰기
            .get(10, TimeUnit.SECONDS)
    }
}
```

한 줄씩:

- `@Component`: Spring 이 이 객체를 만들어 보관합니다 (Bean). `RecordingService` 가 `RecordingEventPublisher` 를 달라고 하면 이게 들어갑니다.
- `: RecordingEventPublisher`: 04번에서 본 아웃바운드 포트(약속)를 Kafka 로 구현한다는 뜻입니다.
- `KafkaTemplate<String, String>`: Spring 이 `application.yml` 의 설정을 보고 만들어 주는 "Kafka 로 보내는 도구"입니다.
  `<String, String>` 은 key 도 문자열, value 도 문자열이라는 뜻입니다.
- `ObjectMapper`: 객체를 JSON 글자로 바꿔 주는 도구 (Jackson 라이브러리). **(Express 라면)** `JSON.stringify`.
- `send(토픽, key, value)`: 메시지 하나를 씁니다.
  - **key = recordingId**: Kafka 는 같은 key 를 항상 같은 파티션에 넣습니다. 같은 녹화에 대한 메시지가 여러 개 생겨도 순서가 지켜집니다 (06번).
- `.get(10, TimeUnit.SECONDS)`: `send()` 는 원래 "보내기 시작했어"하고 바로 돌아옵니다(비동기).
  연습용이라 결과를 최대 10초 기다려서, Kafka 가 꺼져 있으면 POST 요청이 에러로 끝나게 했습니다.
  `application.yml` 의 `max.block.ms: 5000` 때문에 Kafka 에 아예 접속을 못 하면 5초 만에 포기합니다.

## 3. 토픽 만들기 (`KafkaConfig.kt`)

```kotlin
@Bean
fun recordingRegisteredTopic(): NewTopic =
    TopicBuilder.name(KafkaTopics.RECORDING_REGISTERED).partitions(3).replicas(1).build()
```

`NewTopic` Bean 을 등록해두면 앱이 시작할 때 토픽이 없으면 만들어 줍니다.

- `partitions(3)`: 토픽을 3조각으로 나눕니다. 나중에 읽는 프로그램이 최대 3개까지 나눠서 동시에 읽을 수 있습니다.
- `replicas(1)`: 복사본 1개 (= 복사 안 함). 로컬에는 Kafka 가 1대뿐이라 1 이어야 합니다.

## 4. 직접 확인하기

`docker compose up -d` 와 `./gradlew bootRun` 을 한 상태에서:

```bash
# 녹화 하나 등록
bash scripts/demo.sh

# 토픽에 써진 메시지를 처음부터 읽어보기 (key 와 value 가 탭으로 구분돼 나옴)
docker exec recordinghub-kafka /opt/kafka/bin/kafka-console-consumer.sh \
  --bootstrap-server localhost:9092 --topic recording.registered \
  --from-beginning --formatter-property print.key=true --timeout-ms 5000
```

`kafka-console-consumer.sh` 는 Kafka 에 들어 있는 "읽는 프로그램" 예제입니다. 이 서버가 아니라 **바깥의 다른 프로그램이 읽는다**는 게 바로 이런 모습입니다.
브라우저로 보고 싶으면 Kafka UI(http://localhost:8081) → Topics → `recording.registered` → Messages.

## 5. docker-compose 의 리스너 설정 (가장 많이 막히는 곳)

```yaml
KAFKA_LISTENERS: HOST://0.0.0.0:9092,DOCKER://0.0.0.0:29092,CONTROLLER://0.0.0.0:9093
KAFKA_ADVERTISED_LISTENERS: HOST://localhost:9092,DOCKER://kafka:29092
```

Kafka 클라이언트는 처음 접속한 뒤 Kafka 에게 "앞으로 어디로 접속하면 돼?"를 물어보고,
Kafka 가 알려준 주소(**advertised listener**)로 다시 접속합니다.

- 내 PC 에서 도는 Spring 앱 → `localhost:9092` 로 접속 → `localhost:9092` 를 안내받음 ✅
- 컨테이너 안의 kafka-ui → `kafka:29092` 로 접속 → `kafka:29092` 를 안내받음 ✅

리스너를 하나만 두면 둘 중 한쪽이 "접속은 되는데 메시지가 안 오는" 상태가 됩니다.

## 6. 남아 있는 문제: 저장과 발행 사이 (Outbox 패턴)

`RecordingService.register()` 는 ① DB 저장 ② Kafka 발행 을 순서대로 합니다.
①과 ② 사이에 앱이 죽으면 DB 에는 있는데 메시지는 영원히 안 나갑니다. DB 와 Kafka 를 하나로 묶어 "둘 다 하거나 둘 다 안 하거나"를 할 수는 없습니다.

대표적인 해결책이 **Transactional Outbox 패턴**입니다.

1. 녹화를 저장할 때, 같은 DB 안의 `outbox` 테이블에 "보낼 메시지"도 함께 저장 (DB 안이라 둘을 하나로 묶을 수 있음)
2. 별도의 반복 작업이 `outbox` 테이블을 읽어 Kafka 로 보내고 "보냄" 표시

헥사고날 구조 덕분에 이걸 도입해도 **`RecordingEventPublisher` 의 구현만 바꾸면** 됩니다. 서비스 코드는 그대로입니다.

## 기억이 흐릿할 때 다시 볼 것

- 이 서버는 Kafka 에 쓰기만 한다. 읽는 건 다른 프로그램의 일.
- 쓰는 코드는 `RecordingKafkaPublisher` 하나. "메시지 모양으로 바꾸고 → JSON 으로 바꾸고 → send".
- key 를 같게 주면 같은 파티션 → 순서 보장.
- 컨테이너 안/밖에서 접속 주소가 다르다 → advertised listener 2개.
