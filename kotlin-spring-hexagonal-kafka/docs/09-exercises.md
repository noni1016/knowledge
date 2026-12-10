# 09. 실습 과제

구조를 머리로 이해하는 것과 손에 붙는 것은 다릅니다. 아래 과제를 하면서
**"이 코드는 어느 계층에 들어가야 하지?"** 를 매번 스스로 정해보세요. 쉬운 것부터 순서대로입니다.

각 과제마다 `./gradlew test` 가 계속 통과해야 합니다 (특히 `HexagonalArchitectureTest`).

## 과제 1. 센서 종류 추가 (도메인만)

`SensorType` 에 `IMU` 를 추가하세요.

- 어느 파일을 고쳐야 하나요? 컨트롤러나 DB 코드도 고쳐야 하나요?
- `"sensorType":"IMU"` 로 POST 해서 201 이 나오는지 확인하세요.

## 과제 2. 값 검사 규칙 추가 (도메인 + 테스트)

`storageUri` 가 `s3://` 로 시작하지 않으면 등록되지 않게 하세요.

- `Recording.kt` 의 `init { }` 에 `require(...)` 한 줄이면 됩니다.
- `RecordingTest` 에 테스트를 추가하세요. 서비스 코드를 고쳐야 했나요? 왜 아닌가요?

## 과제 3. 차량별 조회 API (인바운드 → 아웃바운드 전부 한 번씩)

`GET /api/recordings?vehicleId=robotaxi-001` 로 특정 차량의 녹화만 조회하게 하세요.
요청 하나가 지나가는 모든 계층을 한 번씩 고치게 됩니다 (01번 6-2절 순서 그대로).

1. 컨트롤러: `@RequestParam(required = false) vehicleId: String?` 추가
2. 인바운드 포트: `GetRecordingQuery.list(vehicleId: String?)`
3. 서비스: 그대로 넘기기
4. 아웃바운드 포트: `RecordingStore.findAll(vehicleId: String?)`
5. 어댑터: Spring Data 에 `fun findAllByVehicleIdOrderByRegisteredAtDesc(vehicleId: String)` 추가 (이름만 써도 SQL 이 생김)
6. 테스트의 가짜 어댑터(`InMemoryRecordingStore`)도 새 약속에 맞게 고치기

## 과제 4. Kafka 메시지에 필드 추가

메시지에 `durationSeconds` 를 추가하세요.

- `RecordingRegistered`(도메인 이벤트), `RecordingRegisteredMessage`(메시지 계약), `RecordingKafkaPublisher`(변환) 중 어디를 고쳐야 하나요?
- `kafka-console-consumer.sh` 로 새 필드가 보이는지 확인하세요 (07번 4절).

## 과제 5. 읽는 프로그램 만들어 보기 (Kafka 컨슈머)

지금은 쓰기만 합니다. 이번엔 **다른 프로그램 입장**이 되어 읽어 보세요.

- 가장 쉬운 방법: 이 저장소의 Python 노트북 프로젝트처럼, Python 에서 `kafka-python` 라이브러리로
  `recording.registered` 를 읽어 출력하는 스크립트를 따로 만들기. "다른 언어, 다른 프로그램이 같은 메시지를 읽는다"를 체감할 수 있습니다.
- Spring 으로 해보고 싶으면 `@KafkaListener(topics = ["recording.registered"], groupId = "my-reader")` 가 붙은 함수를 가진 클래스를 만들면 됩니다.
  헥사고날 구조에서는 이게 **인바운드 어댑터**가 됩니다 (`adapter/inbound/kafka/`). HTTP 컨트롤러와 똑같이 "받아서 → 유스케이스 호출"만 합니다.
- 읽는 프로그램을 2개 띄우고 같은 groupId / 다른 groupId 일 때 각각 메시지를 어떻게 나눠 받는지 확인하세요 (06번 3절).

## 과제 6. 아웃바운드 포트 교체 (헥사고날의 본론)

`RecordingEventPublisher` 를 구현하는 `LoggingEventPublisher`(Kafka 대신 로그만 찍음)를 만들고,
`application.yml` 의 설정값 하나로 Kafka 구현과 바꿔 끼울 수 있게 해보세요. (힌트: `@ConditionalOnProperty`)

- 서비스 코드와 서비스 테스트는 한 줄도 안 바뀌어야 합니다.

## 과제 7 (도전). Transactional Outbox

07번 문서 6절의 "저장과 발행 사이" 문제를 해결하세요.

1. `outbox_events` 테이블 + JPA 엔티티 추가
2. `OutboxEventPublisher : RecordingEventPublisher` → Kafka 대신 outbox 테이블에 INSERT
3. `@Scheduled` 로 1초마다 아직 안 보낸 행을 읽어 `KafkaTemplate` 으로 보내고 "보냄" 표시
4. 녹화 저장과 outbox INSERT 가 같은 DB 트랜잭션이 되게 하기

## 과제 8 (MLOps 연결). 데이터셋 스냅샷

등록된 녹화를 모아 "학습용 데이터셋 버전"을 만드는 기능을 설계해보세요.

- 도메인: `Dataset(id, version, recordingIds, createdAt)`
- 유스케이스: `CreateDatasetSnapshotUseCase`
- 이벤트: `dataset.created` 토픽 → 학습 파이프라인이 읽어간다고 상상
- 로보택시 → 가정용 로봇으로 넘어가도 "센서 데이터 수집 → 데이터셋 버전 → 학습" 흐름은 그대로입니다.
