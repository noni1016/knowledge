# 02. 헥사고날 아키텍처는 왜 쓰나

## 1. 흔한 시작: 한 파일에 다 넣기

처음 서버를 만들 때는 보통 요청 처리 함수 안에 모든 걸 넣습니다. Express + MySQL 이라면 이런 모양이죠.

```js
app.post("/api/recordings", async (req, res) => {
  if (req.body.durationSeconds < 0) return res.status(400).send("bad");        // 입력 검사
  await db.query("INSERT INTO recordings ...", [...]);                           // DB 저장
  await kafkaProducer.send({ topic: "recording.registered", ... });              // 메시지 발행
  res.status(201).json({ ... });                                                 // 응답
});
```

작을 때는 이게 제일 빠릅니다. 그런데 기능이 늘어나면 이런 일이 생깁니다.

- "차량 ID 는 비면 안 된다" 같은 **규칙**이 여러 요청 함수에 복사돼 흩어진다.
- 같은 등록 기능을 HTTP 말고 다른 입구(예: 배치 스크립트)에서도 쓰고 싶으면 이 함수 내용을 또 복사해야 한다.
- 테이블 컬럼 이름 하나 바꾸면 SQL 이 들어간 모든 함수를 찾아 고쳐야 한다.
- 이 함수를 테스트하려면 진짜 MySQL 과 Kafka 를 띄워야 한다.

공통 원인은 **비즈니스 규칙과 기술(HTTP, SQL, Kafka)이 한 덩어리로 섞여 있다**는 것입니다.

그래서 보통은 파일을 "라우터 → 서비스 → DB 접근" 으로 나누는 **레이어드 구조**로 갑니다.
그것만으로도 많이 좋아지지만, 서비스가 여전히 DB 라이브러리를 직접 부르기 때문에 위 문제 중 3, 4번이 남습니다.
헥사고날은 여기서 한 걸음 더 나갑니다.

## 2. 헥사고날(포트와 어댑터)의 아이디어

> 비즈니스 로직을 가운데 두고, 바깥 세상과는 **포트(인터페이스)** 로만 이야기한다.
> 바깥 기술은 **어댑터** 가 포트에 맞춰 끼워진다.

```
              ┌───────────────────── adapter (바깥) ─────────────────────┐
              │                                                          │
  HTTP 요청 ──▶│ RecordingController         RecordingPersistenceAdapter ─┼──▶ PostgreSQL
              │       │                     RecordingKafkaPublisher ─────┼──▶ Kafka
              │       │                                ▲                 │
              │       ▼ 인바운드 포트                    │ 아웃바운드 포트    │
              │  ┌────────────────── application ──────┴────────────┐    │
              │  │ RegisterRecordingUseCase    RecordingStore         │    │
              │  │ GetRecordingQuery           RecordingEventPublisher│    │
              │  │ RecordingService (순서 조율)                        │    │
              │  │      ┌────────────── domain ──────────────┐        │    │
              │  │      │ Recording, RecordingRegistered      │        │    │
              │  │      └─────────────────────────────────────┘        │    │
              │  └─────────────────────────────────────────────────────┘    │
              └──────────────────────────────────────────────────────────┘
```

육각형 모양 자체에는 의미가 없습니다. "입구(포트)가 여러 개 달린 도형"을 그리다 보니 육각형이 된 것뿐입니다.

### 두 종류의 포트

| | 인바운드 포트 (driving) | 아웃바운드 포트 (driven) |
|---|---|---|
| 방향 | 바깥 → 앱 | 앱 → 바깥 |
| 뜻 | "이 앱에게 시킬 수 있는 일" | "이 앱이 바깥에 부탁하는 일" |
| 예 | `RegisterRecordingUseCase`, `GetRecordingQuery` | `RecordingStore`, `RecordingEventPublisher` |
| 구현하는 쪽 | `RecordingService` (앱 안) | `RecordingPersistenceAdapter`, `RecordingKafkaPublisher` (어댑터) |
| 호출하는 쪽 | 컨트롤러 (어댑터) | `RecordingService` (앱 안) |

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
2. **입구를 늘리기 쉽다**: HTTP 로 받던 등록 기능을 Kafka 메시지나 배치 스크립트로도 받고 싶으면
   인바운드 어댑터만 추가해서 `RegisterRecordingUseCase` 를 부르면 된다. 서비스는 그대로다.
3. **기술 교체가 국소적이다**: Kafka → RabbitMQ 로 바꾸면 `adapter/*/kafka` 만 바뀐다.
4. **비즈니스 규칙이 한곳에 모인다**: "차량 ID 는 비면 안 된다" 같은 규칙은 `Recording` 안에만 있다.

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
