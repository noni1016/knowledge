# 01. 백엔드와 Spring Boot 기초 (처음부터)

이 문서는 백엔드를 거의 모른다고 가정하고 씁니다.
Node Express + MySQL 로 로컬 서버를 띄워본 적이 있다면 군데군데 나오는 **(Express 라면)** 메모가 도움이 될 거예요.
몰라도 읽는 데는 지장 없습니다.

---

## 1. 백엔드 서버가 하는 일

"서버"는 **계속 켜져 있으면서, 요청이 오면 처리하고 답을 돌려주는 프로그램**입니다.

```
  클라이언트 (브라우저, 앱, curl, 다른 서버)               서버 (이 프로젝트)
  ───────────────────────────────────────             ─────────────────────
  "녹화 하나 등록해줘" ──── HTTP 요청 ────▶             받아서 처리
                     ◀──── HTTP 응답 ────              "등록했어. id 는 abc-123"
```

### HTTP 요청은 4가지로 이루어져 있습니다

| 구성 | 뜻 | 이 프로젝트 예 |
|---|---|---|
| **메서드** | 무엇을 하고 싶은지 | `POST`(새로 만들기), `GET`(조회) |
| **경로(path)** | 무엇에 대해 | `/api/recordings`, `/api/recordings/abc-123` |
| **헤더** | 부가 정보 | `Content-Type: application/json` (본문이 JSON 이라는 뜻) |
| **본문(body)** | 보내는 데이터 | `{"vehicleId": "robotaxi-001", ...}` |

### HTTP 응답은 2가지가 핵심입니다

| 구성 | 뜻 | 예 |
|---|---|---|
| **상태 코드** | 결과가 어땠는지 숫자로 | `200` 성공, `201` 새로 만들었음, `400` 요청이 잘못됨, `404` 없음, `409` 지금 상태에선 불가, `500` 서버 오류 |
| **본문** | 결과 데이터 | `{"id": "abc-123", "vehicleId": "robotaxi-001", ...}` |

### JSON

서버와 클라이언트가 데이터를 주고받는 텍스트 형식입니다. `{ "이름": 값 }` 모양이에요.
Kotlin 코드 안에서는 객체로 다루고, 밖으로 나갈 때만 JSON 글자로 바뀝니다. 이 변환을 **직렬화**라고 부르고 Spring 이 자동으로 해줍니다.

### API

"이 주소로 이런 요청을 보내면 이런 답을 준다"는 약속 목록입니다. 이 프로젝트의 API 는 이게 전부예요.

| 요청 | 하는 일 |
|---|---|
| `POST /api/recordings` | 녹화 메타데이터 등록 |
| `GET /api/recordings/{id}` | 녹화 하나 조회 |
| `GET /api/recordings` | 전체 목록 조회 |

POST 로 등록하면 서버는 두 가지를 합니다. ① DB 에 저장하고 ② Kafka 에 "녹화가 등록됐다"는 메시지를 씁니다.
Kafka 에 쓴 메시지는 이 서버가 아니라 **다른 프로그램(예: 학습 데이터 파이프라인)이 읽어가는 용도**입니다 (06번).

직접 보내보면 이렇게 생겼습니다 (`scripts/demo.sh` 에 있는 것과 같음).

```bash
curl -X POST http://localhost:8080/api/recordings \
  -H 'Content-Type: application/json' \
  -d '{"vehicleId":"robotaxi-001","sensorType":"CAMERA","durationSeconds":60,"sizeBytes":120000000,"storageUri":"s3://av-raw/front.mp4"}'
```

---

## 2. 데이터베이스(DB)는 왜 필요한가

서버 프로그램의 변수에 저장하면 서버를 끄는 순간 다 사라집니다. 그래서 **꺼져도 남는 저장소**인 DB 에 저장합니다.
이 프로젝트는 PostgreSQL 을 씁니다. MySQL 과 같은 종류(관계형 DB)라서 표(테이블)에 행(row) 단위로 저장합니다.

```
recordings 테이블
┌──────────┬──────────────┬─────────────┬─────────────┐
│ id       │ vehicle_id   │ sensor_type │ duration_s  │
├──────────┼──────────────┼─────────────┼─────────────┤
│ abc-123  │ robotaxi-001 │ CAMERA      │ 60          │
│ def-456  │ robotaxi-002 │ LIDAR       │ 120         │
└──────────┴──────────────┴─────────────┴─────────────┘
```

**(Express 라면)** `connection.query("INSERT INTO recordings ...")` 처럼 SQL 을 직접 썼을 거예요.
이 프로젝트는 **JPA** 라는 도구를 써서, Kotlin 객체를 넘기면 SQL 을 대신 만들어 실행하게 합니다 (05번 문서).

---

## 3. Kotlin 을 읽기 위한 최소 문법

| Kotlin | 뜻 |
|---|---|
| `val x = 1` | 바꿀 수 없는 변수 (JS 의 `const`) |
| `var y = 2` | 바꿀 수 있는 변수 (JS 의 `let`) |
| `fun add(a: Int, b: Int): Int { return a + b }` | 함수. 매개변수와 반환값에 타입을 적는다 |
| `fun add(a: Int, b: Int) = a + b` | 한 줄짜리 함수는 `=` 로 줄여 쓴다 |
| `String?` | null 일 수도 있는 문자열. `?` 가 없으면 null 불가 |
| `x ?: "기본값"` | x 가 null 이면 "기본값" |
| `x?.length` | x 가 null 이 아닐 때만 `.length` |
| `class A(val name: String)` | 클래스 + 생성자 + 필드를 한 줄로. `A("홍길동")` 으로 만든다 (`new` 안 씀) |
| `data class P(val a: Int)` | 값만 담는 클래스. 비교, 출력, 복사가 자동 |
| `interface Store { fun save(x: X) }` | "이런 함수가 있어야 한다"는 약속만 정의 (구현 없음) |
| `class JpaStore : Store` | `Store` 약속을 지키는(구현하는) 클래스 |
| `object Topics { const val A = "a" }` | 하나만 존재하는 객체. 상수 모음으로 자주 씀 |
| `when (x) { A -> ...; B -> ... }` | switch 문 |
| `listOf(1, 2).map { it * 2 }` | `[1, 2].map(x => x * 2)`. `it` 은 인자 하나일 때 자동 이름 |
| `require(조건) { "메시지" }` | 조건이 거짓이면 `IllegalArgumentException` 발생 (입력이 잘못됨) |
| `check(조건) { "메시지" }` | 조건이 거짓이면 `IllegalStateException` 발생 (지금 상태에서 불가) |

---

## 4. Spring Boot 는 무엇인가

웹서버를 처음부터 짜려면 "8080 포트 열기, 요청 글자 파싱하기, JSON 변환, DB 연결 관리, 에러 응답 만들기..."를 다 해야 합니다.
**Spring Boot** 는 이런 공통 작업을 대신 해주는 **프레임워크**입니다. 우리는 "이 요청이 오면 이 함수 실행" 같은 핵심만 씁니다.

**(Express 라면)** Express 도 프레임워크지만 작은 편이라 많은 걸 직접 골라 붙였을 거예요.
Spring Boot 는 웹, DB, Kafka, 테스트 도구까지 기본 세트로 갖추고 "관례대로 두면 자동 설정"해주는 큰 프레임워크입니다.

### 4-1. 어노테이션 (`@` 로 시작하는 표시)

Spring 코드에는 `@RestController`, `@GetMapping` 같은 표시가 많습니다. 이건 **"Spring 아, 이 클래스/함수는 이런 용도야"** 라고 알려주는 꼬리표입니다.
표시만 붙여두면 Spring 이 시작할 때 읽고 알아서 처리합니다. 이 프로젝트에 나오는 것만 정리하면:

| 어노테이션 | 붙이는 곳 | 의미 |
|---|---|---|
| `@SpringBootApplication` | 시작 클래스 | "여기서부터 앱 시작. 이 패키지 아래를 다 훑어봐" |
| `@RestController` | 클래스 | "HTTP 요청을 받는 클래스야. 반환값은 JSON 으로 바꿔서 응답해" |
| `@RequestMapping("/api/recordings")` | 클래스 | 이 클래스 모든 주소의 공통 앞부분 |
| `@PostMapping`, `@GetMapping("/{id}")` | 함수 | "이 메서드+경로 요청이 오면 이 함수 실행" |
| `@RequestBody` | 매개변수 | "요청 본문 JSON 을 이 객체로 바꿔서 넣어줘" |
| `@PathVariable` | 매개변수 | 경로의 `{id}` 부분을 넣어줘 |
| `@Valid` | 매개변수 | DTO 에 적힌 검증 규칙(`@NotBlank` 등)을 검사해. 어기면 400 |
| `@Component` | 클래스 | "이 클래스 객체 하나 만들어서 보관해줘" (아래 4-2) |
| `@Configuration` + `@Bean` | 클래스 + 함수 | "이 함수가 돌려주는 객체를 보관해줘" (아래 4-2) |
| `@Entity`, `@Table`, `@Id` | 클래스, 필드 | "이 클래스는 DB 테이블이야" (05번) |

**(Express 라면)** `app.post("/api/recordings", handler)` 처럼 코드로 연결하던 것을, Spring 은 함수 위에 `@PostMapping` 꼬리표를 붙여서 연결합니다.

### 4-2. Bean 과 의존성 주입 (가장 중요하고 가장 헷갈리는 개념)

`RecordingController` 는 일을 하려면 `RecordingService` 가 필요하고,
`RecordingService` 는 DB 에 저장하는 `RecordingPersistenceAdapter` 와 Kafka 로 보내는 `RecordingKafkaPublisher` 가 필요합니다.
이렇게 "내가 일하려면 필요한 다른 객체"를 **의존성**이라고 합니다.

Spring 없이 직접 짜면 프로그램 시작할 때 이렇게 순서대로 만들어서 연결해야 합니다.

```kotlin
val jpaRepository = ...                                   // DB 연결 도구
val store = RecordingPersistenceAdapter(jpaRepository)
val publisher = RecordingKafkaPublisher(kafkaTemplate, objectMapper)
val service = RecordingService(store, publisher, Clock.systemUTC())
val controller = RecordingController(service, service)
```

클래스가 수십 개가 되면 이 순서를 사람이 관리하기 힘듭니다. 그래서 Spring 이 대신 합니다.

1. 시작할 때 `@Component`, `@RestController` 가 붙은 클래스와 `@Bean` 함수를 전부 찾는다.
2. 각 클래스의 **생성자 매개변수 타입**을 보고 "이걸 만들려면 저게 먼저 필요하구나" 순서를 알아낸다.
3. 순서대로 객체를 하나씩 만들어서 보관한다. 이렇게 Spring 이 만들어 보관하는 객체를 **Bean** 이라고 부른다.
4. 필요한 곳에 생성자로 넣어준다. 이걸 **의존성 주입(DI, Dependency Injection)** 이라고 부른다.

그래서 이 프로젝트 코드에는 `RecordingService(...)` 를 직접 부르는 곳이 `ApplicationConfig.kt` 한 군데뿐이고,
컨트롤러는 생성자에 "나는 `RegisterRecordingUseCase` 가 필요해"라고 적기만 합니다.

```kotlin
@RestController
class RecordingController(
    private val registerRecordingUseCase: RegisterRecordingUseCase,   // ← Spring 이 알맞은 Bean 을 넣어줌
)
```

여기서 `RegisterRecordingUseCase` 는 인터페이스(약속)입니다. Spring 은 Bean 들 중에서 그 약속을 구현한 것(`RecordingService`)을 찾아서 넣습니다.
**"필요한 건 약속(인터페이스)으로만 말하고, 진짜 구현은 Spring 이 끼워준다"** 는 점이 02번 헥사고날 구조의 기반이 됩니다.

Bean 을 등록하는 방법은 두 가지입니다.

| 방법 | 어떻게 | 이 프로젝트에서 |
|---|---|---|
| 클래스에 꼬리표 | `@Component`, `@RestController` 를 붙인다 | 어댑터들 (컨트롤러, DB 어댑터, Kafka 어댑터) |
| 설정 파일에서 직접 | `@Configuration` 클래스 안에 `@Bean` 함수 | `RecordingService` (`config/ApplicationConfig.kt`) |

왜 서비스만 두 번째 방법을 쓰는지는 04번 문서에서 설명합니다.

---

## 5. 프로젝트를 이루는 파일들

| 파일 | 역할 |
|---|---|
| `build.gradle.kts` | 어떤 라이브러리를 쓰는지 적는 곳. **(Express 라면)** `package.json` |
| `./gradlew` | 빌드 도구 Gradle 실행기. 설치 없이 처음 실행하면 알아서 내려받는다. **(Express 라면)** `npm` |
| `src/main/kotlin/...` | 실제 코드 |
| `src/main/resources/application.yml` | 설정 (DB 주소, Kafka 주소, 포트). **(Express 라면)** `.env` |
| `src/test/kotlin/...` | 테스트 코드 |
| `docker-compose.yml` | Kafka, PostgreSQL 을 내 PC 에 띄우는 설정 |

자주 쓰는 명령:

| 명령 | 하는 일 |
|---|---|
| `./gradlew bootRun` | 서버 실행 (**Express 라면** `node index.js`) |
| `./gradlew test` | 테스트 실행 (**Express 라면** `npm test`) |
| `./gradlew build` | 실행 파일(jar) 만들기 |

---

## 6. 요청 하나가 처리되는 길 따라가기

GitHub 에서 코드를 볼 때 이 순서로 파일을 열어보세요.
코드는 모두 `src/main/kotlin/com/example/recordinghub/` 아래에 있습니다.

### 6-1. POST: 등록 → DB 저장 → Kafka 쓰기

함수가 함수를 부르는 구조라서 **들여쓰기 = "안에서 부른다"** 로 읽으면 됩니다.
5, 6, 7번은 모두 4번 `RecordingService.register()` 함수 **안에서** 차례로 불립니다.

```
1. RecordingController.register()                 adapter/inbound/web/RecordingController.kt
   │  요청 JSON 이 RegisterRecordingRequest 객체로 바뀌어 들어옴
   │
   ├─ 2. request.toCommand()                       adapter/inbound/web/RecordingDtos.kt
   │     요청 객체 → RegisterRecordingCommand 로 변환
   │
   ├─ 3~4. registerRecordingUseCase.register(command)
   │     3. 컨트롤러는 약속(인터페이스)만 보고 부름   application/port/inbound/RegisterRecordingUseCase.kt
   │     4. 실제로 실행되는 건 RecordingService      application/service/RecordingService.kt
   │     │
   │     ├─ 5. Recording.register(...)              domain/Recording.kt
   │     │     녹화 객체 생성 + 값 검사 (빈 차량 ID, 음수 길이면 여기서 에러 → 400)
   │     │
   │     ├─ 6. recordingStore.save(recording)       adapter/outbound/persistence/RecordingPersistenceAdapter.kt
   │     │     DB 에 INSERT
   │     │
   │     └─ 7. eventPublisher.publish(...)          adapter/outbound/kafka/RecordingKafkaPublisher.kt
   │           Kafka 의 recording.registered 토픽에 메시지 쓰기
   │
   └─ 8. RecordingResponse.from(...)               adapter/inbound/web/RecordingDtos.kt
         결과를 응답 모양으로 바꿔 201 응답
```

4번 함수의 실제 코드가 위 5~7번 그대로입니다.

```kotlin
override fun register(command: RegisterRecordingCommand): Recording {
    val recording = Recording.register(...)              // 5
    val saved = recordingStore.save(recording)           // 6
    eventPublisher.publish(RecordingRegistered(...))     // 7
    return saved                                         // → 8 로 돌아감
}
```

같은 이름 `register` 가 두 개라 헷갈릴 수 있습니다. `RecordingService.register()`(4번, 순서 담당) 와
`Recording.register()`(5번, 객체 생성 담당) 는 다른 함수입니다. 앞에 붙은 이름으로 구분하세요.
`Recording.register` 는 `companion object` 안에 있어서 객체 없이 클래스 이름으로 바로 부릅니다 (JS 의 `static` 과 같음).

### 6-2. GET: 조회

```
1. RecordingController.get(id)                     adapter/inbound/web/RecordingController.kt
   └─ 2. getRecordingQuery.get(RecordingId.from(id))
         └─ RecordingService.get()                 application/service/RecordingService.kt
               └─ 3. recordingStore.findById(id)   adapter/outbound/persistence/RecordingPersistenceAdapter.kt
                     DB 에서 SELECT. 없으면 RecordingNotFoundException → 404
   └─ 4. RecordingResponse.from(...) → 200 응답
```

## 기억이 흐릿할 때 다시 볼 것

- HTTP = 메서드 + 경로 + 본문 → 상태 코드 + 본문.
- `@` 꼬리표는 "Spring 아, 이건 이런 용도야".
- Bean = Spring 이 만들어 보관하는 객체. 생성자 매개변수에 적으면 알아서 넣어준다 (의존성 주입).
- 설정은 `application.yml`, 라이브러리는 `build.gradle.kts`.
