# 09. 실습 과제

구조를 머리로 이해하는 것과 손에 붙는 것은 다릅니다. 아래 과제를 하면서
**"이 코드는 어느 계층에 들어가야 하지?"** 를 매번 스스로 정해보세요. 쉬운 것부터 순서대로입니다.

각 과제마다 `./gradlew test` 가 계속 초록색이어야 합니다 (특히 `HexagonalArchitectureTest`).

## 과제 1. 센서 종류 추가 (도메인만)

`SensorType` 에 `IMU`(최소 1,000 B/s)를 추가하세요.

- 어느 파일을 고쳐야 하나요? 컨트롤러나 DB 코드도 고쳐야 하나요?
- `QualityPolicyTest` 에 IMU 테스트를 추가하세요.

> 확인 포인트: enum 하나 추가로 API, DB, Kafka 가 다 따라옵니다. 규칙이 도메인에 모여 있어서입니다.

## 과제 2. 품질 규칙 추가 (도메인 + 테스트)

`vehicleId` 가 `robotaxi-` 또는 `homebot-` 으로 시작하지 않으면 반려하는 규칙을 `QualityPolicy` 에 추가하세요.

- 서비스(`RecordingService`) 코드를 고쳐야 하나요? 왜 아닌가요?

## 과제 3. 수동 재검증 API (인바운드 어댑터 추가)

`POST /api/recordings/{id}/revalidate` 를 만드세요. 이미 있는 `ValidateRecordingUseCase` 를 컨트롤러에서 호출하면 됩니다.

- 이 기능을 위해 application 계층을 고칠 필요가 있었나요?
- 이미 `VALIDATED` 인 녹화에 호출하면 어떻게 되나요? (힌트: 멱등성)

## 과제 4. 새 컨슈머 그룹 (Kafka)

`recording.validated` 를 구독해서 **반려된 녹화만** 로그로 경고하는 `RejectedRecordingAlertListener` 를
그룹 `recording-alert` 로 추가하세요.

- 프로듀서 코드를 고쳐야 하나요?
- Kafka UI 의 Consumers 메뉴에서 그룹이 3개로 늘어난 걸 확인하세요.
- 앱을 껐다 켰을 때 예전 메시지를 다시 처리하나요? `auto-offset-reset` 과 커밋된 오프셋으로 설명해보세요.

## 과제 5. 파티션과 병렬 처리 눈으로 보기

```bash
./gradlew bootRun                                          # 터미널 1 (8080)
./gradlew bootRun --args='--server.port=8082'              # 터미널 2
```

`kafka-consumer-groups.sh --describe --group recording-validator` 로 두 인스턴스가 파티션을 나눠 가진 걸 확인하세요.
한쪽을 끄면 몇 초 뒤 다른 쪽이 파티션 3개를 다 가져갑니다 (리밸런싱).

## 과제 6. 아웃바운드 포트 교체 (헥사고날의 본론)

`RecordingEventPublisher` 를 구현하는 `LoggingEventPublisher`(그냥 로그만 찍음)를 만들고,
`application.yml` 의 설정값 하나로 Kafka 구현과 바꿔 끼울 수 있게 해보세요.
(힌트: `@ConditionalOnProperty`)

- 서비스 코드와 서비스 테스트는 한 줄도 안 바뀌어야 합니다.

## 과제 7 (도전). Transactional Outbox

07번 문서 6절의 이중 쓰기 문제를 해결하세요.

1. `outbox_events` 테이블 + JPA 엔티티 추가
2. `OutboxEventPublisher : RecordingEventPublisher` → Kafka 대신 outbox 테이블에 INSERT
3. `@Scheduled` 로 1초마다 미발행 행을 읽어 `KafkaTemplate` 으로 보내고 `published_at` 기록
4. `RecordingService.register()` 의 저장과 outbox INSERT 가 같은 트랜잭션이 되게 하기
   (힌트: 서비스에 Spring 을 안 붙이려면 트랜잭션은 어디서 걸어야 할까요? 인바운드 어댑터? `TransactionTemplate`?)

## 과제 8 (MLOps 연결). 데이터셋 스냅샷

`VALIDATED` 된 녹화를 모아 "학습용 데이터셋 버전"을 만드는 기능을 설계해보세요.

- 도메인: `Dataset(id, version, recordingIds, createdAt)`
- 유스케이스: `CreateDatasetSnapshotUseCase`
- 이벤트: `dataset.created` 토픽 → 이걸 학습 파이프라인(예: 이 저장소의 `food101-classification` 같은 학습 노트북)이 구독한다고 상상
- 로보택시 → 가정용 로봇으로 넘어가도 "센서 데이터 수집 → 품질 검사 → 데이터셋 버전 → 학습" 흐름은 그대로입니다.
