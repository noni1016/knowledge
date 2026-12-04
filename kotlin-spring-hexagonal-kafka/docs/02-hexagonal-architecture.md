# 02. 헥사고날 아키텍처는 왜 쓰나

## 1. 흔한 시작: 레이어드 구조

FastAPI 튜토리얼대로 짜면 보통 이렇게 됩니다.

```
router.py  →  service.py  →  crud.py (SQLAlchemy)  →  DB
```

작을 때는 문제없습니다. 그런데 커지면 이런 일이 생깁니다.

- `service.py` 가 SQLAlchemy 모델을 직접 받고 돌려준다 → DB 컬럼 하나 바꾸면 서비스 로직까지 수정
- 비즈니스 규칙("REJECTED 된 건 다시 검증 못 함")이 router, service, crud 에 흩어진다
- 서비스 테스트를 하려면 DB 를 띄워야 한다
- Kafka 를 붙이면 service 안에 `producer.send(...)` 가 섞여 들어간다

공통 원인은 **비즈니스 로직이 인프라(DB, Kafka, HTTP)에 의존한다**는 것입니다.

## 2. 헥사고날(포트와 어댑터)의 아이디어

> 비즈니스 로직을 가운데 두고, 바깥 세상과는 **포트(인터페이스)** 로만 이야기한다.
> 바깥 기술은 **어댑터** 가 포트에 맞춰 끼워진다.

```
                 ┌──────────────── adapter (바깥) ────────────────┐
                 │                                                │
   HTTP 요청 ──▶ │ RecordingController        RecordingPersistence │ ──▶ PostgreSQL
 Kafka 메시지 ──▶ │ RecordingValidatorListener RecordingKafkaPub..  │ ──▶ Kafka
                 │        │                          ▲            │
                 │        ▼ (인바운드 포트)             │ (아웃바운드 포트)
                 │   ┌──────────── application ──────┴──────┐     │
                 │   │  RegisterRecordingUseCase   RecordingStore │     │
                 │   │  RecordingService (순서 조율)               │     │
                 │   │       ┌──────── domain ────────┐   │     │
                 │   │       │ Recording, QualityPolicy │   │     │
                 │   │       └──────────────────────────┘   │     │
                 │   └──────────────────────────────────────┘     │
                 └────────────────────────────────────────────────┘
```

육각형 모양 자체에는 의미가 없습니다. "입구(포트)가 여러 개 달린 도형"을 그리다 보니 육각형이 된 것뿐입니다.

### 두 종류의 포트

| | 인바운드 포트 (driving) | 아웃바운드 포트 (driven) |
|---|---|---|
| 방향 | 바깥 → 앱 | 앱 → 바깥 |
| 뜻 | "이 앱에게 시킬 수 있는 일" | "이 앱이 바깥에 부탁하는 일" |
| 예 | `RegisterRecordingUseCase`, `ValidateRecordingUseCase` | `RecordingStore`, `RecordingEventPublisher` |
| 구현하는 쪽 | `RecordingService` (앱 안) | `RecordingPersistenceAdapter`, `RecordingKafkaPublisher` (어댑터) |
| 호출하는 쪽 | 컨트롤러, Kafka 리스너 (어댑터) | `RecordingService` (앱 안) |

## 3. 가장 중요한 규칙: 의존성 방향

```
adapter  ──▶  application  ──▶  domain
```

- `domain` 은 아무것도 import 하지 않는다 (Kotlin 표준 라이브러리만).
- `application` 은 `domain` 만 import 한다. Spring 도 import 하지 않는다.
- `adapter` 는 둘 다 import 해도 된다.

그런데 이상하지 않나요? `RecordingService` 는 DB 에 저장해야 하는데 어댑터를 import 하지 않는다니.
→ 이게 **의존성 역전(DIP)** 입니다. 서비스는 자기가 정의한 `RecordingStore` 인터페이스만 부르고,
실제 구현체는 바깥(어댑터)에서 그 인터페이스를 구현해서 Spring 이 끼워 넣어줍니다.
**인터페이스의 주인이 application 쪽**이라서 화살표가 안쪽을 향하게 됩니다.

이 규칙은 `src/test/.../architecture/HexagonalArchitectureTest.kt` 가 ArchUnit 으로 자동 검사합니다.

## 4. 그래서 얻는 것

1. **테스트가 쉽다**: 서비스 테스트에 DB/Kafka 가 필요 없다. 가짜 어댑터를 끼우면 끝 (08번).
2. **입구를 늘리기 쉽다**: HTTP 로 받던 기능을 Kafka 로도 받고 싶으면 인바운드 어댑터만 추가.
   실제로 `ValidateRecordingUseCase` 는 지금 Kafka 리스너가 부르지만, 관리자용 HTTP API 로 다시 검증하게 만들 때 서비스는 그대로 둡니다.
3. **기술 교체가 국소적이다**: Kafka → RabbitMQ 로 바꾸면 `adapter/*/kafka` 만 바뀐다.
4. **비즈니스 규칙이 한곳에 모인다**: 상태 전이 규칙은 `Recording` 안에만 있다.

## 5. 비용 (솔직하게)

- 파일이 많아진다. 같은 "녹화"를 표현하는 클래스가 `RegisterRecordingRequest`, `RegisterRecordingCommand`,
  `Recording`, `RecordingJpaEntity`, `RecordingRegisteredMessage` 로 5개나 된다.
- 변환(mapping) 코드가 생긴다.
- CRUD 만 하는 작은 서비스에는 과할 수 있다.

실무에서는 팀이 "어디까지 엄격하게 할지"를 정합니다. 이 프로젝트는 학습용이라 **교과서대로 엄격하게** 나눴습니다.

## 기억이 흐릿할 때 다시 볼 것

- 화살표는 항상 안쪽(`domain`) 으로.
- 인터페이스(포트)는 application 이 소유하고, 어댑터가 구현한다.
- 인바운드 = 앱을 *부르는* 쪽, 아웃바운드 = 앱이 *부르는* 쪽.
