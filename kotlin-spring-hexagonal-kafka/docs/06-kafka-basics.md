# 06. Kafka 기초 개념

Kafka 는 "메시지를 **로그 파일처럼 순서대로 쌓아두고**, 여러 소비자가 각자 자기 위치에서 읽어가는" 시스템입니다.
FastAPI 의 `BackgroundTasks` 나 Celery 큐와 비슷해 보이지만, 핵심 차이는 **읽어도 메시지가 지워지지 않는다**는 점입니다.

## 1. 용어 5개

| 용어 | 뜻 | 이 프로젝트에서 |
|---|---|---|
| **토픽(topic)** | 메시지를 모아두는 이름 붙은 로그 | `recording.registered`, `recording.validated` |
| **파티션(partition)** | 토픽을 나눈 조각. 병렬 처리 단위 | 토픽마다 3개 |
| **오프셋(offset)** | 파티션 안에서 메시지의 번호 (0, 1, 2, ...) | |
| **key** | 메시지가 어느 파티션으로 갈지 정하는 값 | `recordingId` |
| **컨슈머 그룹(consumer group)** | "같은 일을 나눠서 하는 컨슈머들"의 이름 | `recording-validator`, `recording-audit` |

## 2. 그림으로 보기

```
토픽 recording.registered
  파티션 0: [m0][m3][m6] ...
  파티션 1: [m1][m4] ...
  파티션 2: [m2][m5][m7] ...
                       ▲
             key 의 해시값으로 파티션이 정해짐
             → 같은 key 는 항상 같은 파티션
```

```
         ┌───────────── group: recording-validator ───────────┐
         │ 인스턴스 A: 파티션 0, 1      인스턴스 B: 파티션 2      │   ← 나눠서 처리
         └────────────────────────────────────────────────────┘
토픽 ──▶
         ┌───────────── group: recording-audit ───────────────┐
         │ 인스턴스 A: 파티션 0, 1, 2                           │   ← 따로 전부 받음
         └────────────────────────────────────────────────────┘
```

## 3. 꼭 기억할 규칙

1. **순서는 파티션 안에서만 보장된다.** 토픽 전체 순서는 보장되지 않는다.
   그래서 "같은 녹화의 이벤트는 순서대로" 처리하고 싶으면 key 를 `recordingId` 로 준다.
2. **같은 그룹 안에서는 한 파티션을 한 컨슈머만 읽는다.** 파티션이 3개면 같은 그룹에서 동시에 일하는 컨슈머는 최대 3개.
   4번째 인스턴스는 놀게 된다. → 파티션 수 = 병렬 처리 상한.
3. **그룹이 다르면 같은 메시지를 각자 받는다.** 보내는 쪽은 누가 받는지 모른다(느슨한 결합).
   감사 로그 기능을 추가할 때 프로듀서 코드를 한 줄도 안 고친 이유.
4. **오프셋은 그룹별로 저장된다.** 컨슈머가 재시작하면 "그 그룹이 마지막으로 커밋한 오프셋" 다음부터 읽는다.
   처음 보는 그룹은 `auto-offset-reset: earliest` 설정 때문에 맨 처음부터 읽는다.
5. **전달 보장은 기본적으로 최소 한 번(at-least-once).** 중복이 올 수 있으니 컨슈머를 멱등하게.

## 4. Celery / Redis 큐와 비교

| | Celery(+Redis) | Kafka |
|---|---|---|
| 읽으면? | 큐에서 사라짐 | 보존됨 (보존 기간 동안) |
| 같은 메시지를 여러 서비스가? | 큐를 여러 개 만들어야 | 컨슈머 그룹만 다르게 |
| 과거 메시지 다시 처리 | 어려움 | 오프셋을 되돌리면 됨 |
| 주 용도 | 작업(task) 분배 | 이벤트 스트림, 데이터 파이프라인 |

자율주행/로봇 데이터 파이프라인에서 Kafka 를 많이 쓰는 이유가 3번째 줄입니다.
품질 기준을 바꾼 뒤 과거 녹화 이벤트를 처음부터 다시 흘려서 재검사할 수 있습니다.

## 5. 직접 확인해보기 (docker compose 가 떠 있을 때)

```bash
# 토픽 목록
docker exec recordinghub-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list

# 토픽 상세 (파티션 3개 확인)
docker exec recordinghub-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --describe --topic recording.registered

# 메시지 처음부터 읽기 (key 같이 출력)
docker exec recordinghub-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 \
  --topic recording.registered --from-beginning --property print.key=true --property print.partition=true

# 컨슈머 그룹의 파티션별 오프셋과 LAG(밀린 메시지 수)
docker exec recordinghub-kafka /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server localhost:9092 \
  --describe --group recording-validator
```

같은 내용을 브라우저에서 보려면 Kafka UI(http://localhost:8081) → Topics / Consumers 메뉴.

## 기억이 흐릿할 때 다시 볼 것

- 같은 그룹 = 나눠서, 다른 그룹 = 각자 전부.
- 순서 보장이 필요하면 key 를 같게.
- 파티션 수가 병렬 처리 상한.
