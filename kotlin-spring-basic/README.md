# Kotlin + Spring Boot 기초: POST / GET 만 하는 가장 단순한 백엔드

[`kotlin-spring-hexagonal-kafka/`](../kotlin-spring-hexagonal-kafka) 를 보다가
"그래서 어느 파일이 요청을 받고, 어느 파일이 DB 에 저장하는 거지?" 가 잘 안 와닿아서,
**헥사고날도 Kafka 도 Docker 도 빼고** Spring 의 기본 구조만 남긴 프로젝트입니다.

주제는 헥사고날 버전과 똑같이 **센서 녹화 메타데이터(RecordingHub)** 입니다.
같은 기능을 두 방식으로 짜 놨으니 나란히 열어서 비교해 볼 수 있습니다.

| 요청 | 하는 일 |
|---|---|
| `POST /api/recordings` | 녹화 정보를 받아서 DB 에 저장 |
| `GET /api/recordings/{id}` | id 로 하나 조회 (없으면 404) |
| `GET /api/recordings` | 전체 목록 조회 (`?vehicleId=xxx` 로 거르기 가능) |

DB 는 **H2 메모리 DB** 라서 아무것도 설치할 필요가 없습니다. 대신 앱을 끄면 데이터가 사라집니다.

## 실행 방법 (Ubuntu)

준비물은 **JDK 21** 하나뿐입니다. (Gradle 설치 불필요, Docker 불필요)

```bash
cd kotlin-spring-basic

# 앱 실행. "Started RecordingBasicApplication" 이 보이면 8080 포트에 서버가 뜬 것.
# (처음 한 번은 라이브러리를 내려받느라 1~2분 걸림. 끌 때는 Ctrl+C)
./gradlew bootRun
```

다른 터미널을 열고 요청을 보내 봅니다.

```bash
# 1) POST: 저장하기 → 201 Created + 저장된 내용(id 포함)이 돌아옴
curl -i -X POST http://localhost:8080/api/recordings \
  -H 'Content-Type: application/json' \
  -d '{"vehicleId":"robotaxi-007","sensorType":"LIDAR","durationSeconds":60,"sizeBytes":120000000,"storageUri":"s3://av-raw/2026-12-12/top.pcd"}'
# {"id":1,"vehicleId":"robotaxi-007","sensorType":"LIDAR",...,"registeredAt":"2026-12-12T22:03:18.62Z"}

# 2) GET: id 로 하나 조회
curl http://localhost:8080/api/recordings/1

# 3) GET: 전체 목록 / 차량별 목록
curl http://localhost:8080/api/recordings
curl 'http://localhost:8080/api/recordings?vehicleId=robotaxi-007'

# 4) 없는 id → 404
curl -i http://localhost:8080/api/recordings/999

# 5) 잘못된 입력(빈 vehicleId) → 400
curl -i -X POST http://localhost:8080/api/recordings \
  -H 'Content-Type: application/json' \
  -d '{"vehicleId":"","sensorType":"LIDAR","durationSeconds":60,"sizeBytes":1,"storageUri":"s3://x"}'
```

`./gradlew bootRun` 터미널을 보면 요청마다 `Hibernate: insert into recording ...` 같은 SQL 이 찍힙니다.
우리는 SQL 을 한 줄도 안 썼는데 JPA 가 대신 만들어서 실행한 것입니다.

**DB 안을 직접 보고 싶으면**: 브라우저로 http://localhost:8080/h2-console 접속 →
JDBC URL 칸에 `jdbc:h2:mem:recordings`, User Name `sa`, Password 비움 → Connect →
`SELECT * FROM RECORDING;` 실행.

**자동 테스트**: `./gradlew test` (위 curl 확인과 같은 내용을 코드로 적어둔 것, 4개 통과)

## 파일 구조: 어느 파일이 무슨 일을 하나

코드는 파일 6개가 전부입니다. 전부 한 폴더(`src/main/kotlin/com/example/recordingbasic/`)에 있습니다.

| 파일 | 담당 | 한 줄 설명 |
|---|---|---|
| `RecordingBasicApplication.kt` | 시작점 | `main()`. Spring 을 켜고, 아래 클래스들을 찾아서 객체로 만들어 연결해 준다 |
| `RecordingController.kt` | **HTTP** | "POST /api/recordings 가 오면 이 함수 실행" 을 정하는 곳. 요청이 처음 도착하는 곳 |
| `RecordingDtos.kt` | JSON 모양 | 요청 JSON → 객체, 객체 → 응답 JSON 의 형식. 입력 검증 규칙(`@NotBlank` 등)도 여기 |
| `RecordingService.kt` | **비즈니스 로직** | "무엇을 어떤 순서로 할지". 지금은 단순하지만 기능이 늘면 여기가 커진다 |
| `RecordingRepository.kt` | **DB** | 저장/조회. 인터페이스만 선언하면 Spring 이 `save`, `findById` 등을 자동으로 만들어 준다 |
| `Recording.kt` | 테이블 모양 | `@Entity`. 이 클래스 객체 하나 = DB 테이블 한 줄 |
| `resources/application.yml` | 설정 | DB 주소(H2), 포트(8080) 같은 값 |

핵심은 **Controller → Service → Repository** 3층입니다. 각 층은 바로 아래 층만 부릅니다.

## 요청 하나가 흘러가는 길

`POST /api/recordings` 를 보냈을 때:

```
 curl (JSON)
   │
   ▼
 ① RecordingController.register()          ← @PostMapping 이 붙은 함수
      - JSON 을 RegisterRecordingRequest 로 자동 변환 (@RequestBody)
      - @Valid 로 규칙 검사. 실패하면 여기서 바로 400 응답, 아래로 안 내려감
   │
   ▼
 ② RecordingService.register()
      - 요청 내용으로 Recording 엔티티 객체를 만든다
   │
   ▼
 ③ RecordingRepository.save()
      - JPA 가 INSERT SQL 을 만들어 H2 DB 에 저장, id 번호가 붙는다
   │
   ▼ (저장된 Recording 을 들고 거꾸로 올라옴)
 ① RecordingController
      - RecordingResponse.from(...) 으로 응답 모양으로 옮겨 담고 return
      - Spring 이 JSON 으로 바꿔서 201 Created 로 응답
```

`GET /api/recordings/1` 도 똑같은 길입니다:
Controller.get(1) → Service.get(1) → Repository.findById(1) → (없으면 null → Controller 가 404 응답).

**(Express + MySQL 로 치면)** `router.post(...)` 안에 다 써 넣던
"검증 → INSERT 쿼리 → res.status(201).json(...)" 을 세 파일로 나눠 놓은 것입니다.

## 개념 정리

| 개념 | 이 프로젝트에서 | 한 줄 설명 |
|---|---|---|
| `@RestController` | `RecordingController` | HTTP 요청을 받고 return 값을 JSON 으로 응답하는 클래스 |
| `@PostMapping`, `@GetMapping` | 컨트롤러 함수들 | "이 HTTP 메서드 + 주소로 오면 이 함수 실행" |
| `@RequestBody` / `@PathVariable` / `@RequestParam` | 컨트롤러 파라미터 | 요청 본문 JSON / 주소 속 `{id}` / 주소 뒤 `?vehicleId=` 를 꺼내기 |
| DTO | `RegisterRecordingRequest`, `RecordingResponse` | 주고받는 JSON 의 모양만 정의한 클래스 |
| `@Valid` + `@NotBlank`, `@Min` | 요청 DTO | 입력 검증. 어기면 자동 400 |
| `@Service` | `RecordingService` | 비즈니스 로직 클래스. Spring 이 객체를 하나 만들어 관리 |
| 의존성 주입 (DI) | 생성자 파라미터들 | `new` 안 해도 Spring 이 필요한 객체를 생성자에 넣어줌 |
| `@Transactional` | 서비스 함수 | 함수 안의 DB 작업을 "전부 성공 or 전부 취소" 로 묶음 |
| `JpaRepository` | `RecordingRepository` | 상속만 하면 `save`/`findById`/`findAll` 이 자동으로 생김 |
| `@Entity` | `Recording` | 클래스 = 테이블, 필드 = 컬럼. JPA 가 SQL 을 대신 생성 |
| H2 메모리 DB | `application.yml` | 설치 없이 쓰는 학습용 DB. 앱 끄면 데이터 사라짐 |
| `ResponseEntity` | `get()` | 상태코드(200/404)를 직접 골라서 응답할 때 쓰는 상자 |

## 헥사고날 버전과 비교

같은 기능인데 헥사고날 버전은 파일이 훨씬 많습니다. 아래 표로 "이 파일이 저쪽에서는 어디로 갔나" 를 볼 수 있습니다.

| 이 프로젝트 (기초) | 헥사고날 버전 | 달라진 점 |
|---|---|---|
| `RecordingController.kt` | `adapter/inbound/web/RecordingController.kt` | 거의 같음. 저쪽은 Service 대신 `RegisterRecordingUseCase` **인터페이스**를 부름 |
| `RecordingDtos.kt` | `adapter/inbound/web/RecordingDtos.kt` | 거의 같음 |
| `RecordingService.kt` | `application/service/RecordingService.kt` + `application/port/inbound/*.kt` | 저쪽은 서비스가 "유스케이스 인터페이스"를 구현하는 형태 |
| `RecordingRepository.kt` (JpaRepository 직접 사용) | `application/port/outbound/RecordingStore.kt` (인터페이스) + `adapter/outbound/persistence/*.kt` (구현) | **가장 큰 차이.** 저쪽 서비스는 JPA 를 모르고 `RecordingStore` 라는 자기 인터페이스만 부름. JPA 로 실제 저장하는 건 어댑터가 함 |
| `Recording.kt` (엔티티 하나) | `domain/Recording.kt` (순수 객체) + `RecordingJpaEntity.kt` (DB용) | 저쪽은 "업무 규칙 객체" 와 "DB 테이블 객체" 를 분리 |
| (없음) | `adapter/outbound/kafka/*`, `RecordingEventPublisher.kt` | Kafka 전송. 이쪽엔 없음 |

한 줄로 말하면: **기초 버전은 Service 가 Repository(JPA)를 직접 부르고, 헥사고날은 그 사이에 인터페이스(포트)를 하나 끼워서
Service 가 DB 나 Kafka 같은 기술을 모르게 만든 것** 입니다.
그래서 헥사고날은 DB 를 바꾸거나 가짜 저장소로 테스트하기 쉬운 대신, 파일 수가 늘어납니다.
이 프로젝트가 편해지면 헥사고날 버전의 `RecordingController → RegisterRecordingUseCase → RecordingService → RecordingStore → RecordingPersistenceAdapter`
흐름을 위의 ①②③ 과 짝지어 따라가 보세요.

## 기억이 흐릿할 때 특히 다시 볼 것

- 요청이 어디로 들어오는지 모르겠다 → `RecordingController.kt` 의 `@PostMapping` / `@GetMapping`
- 3층 구조가 헷갈린다 → 위의 **요청 하나가 흘러가는 길** 그림
- SQL 을 안 썼는데 어떻게 저장되나 → `RecordingRepository.kt` 주석 + bootRun 로그의 `Hibernate: insert ...`
- 왜 엔티티와 DTO 를 나누나 → `RecordingDtos.kt` 맨 위 주석
- `new` 를 안 하는데 객체가 어디서 오나 → `RecordingBasicApplication.kt` 주석 (의존성 주입)

## 다음에 더 해볼만한 것

1. `PUT /api/recordings/{id}` (수정), `DELETE /api/recordings/{id}` (삭제) 추가해 보기 — Repository 에 이미 `save`, `deleteById` 가 있다
2. `findBySensorType(...)` 을 Repository 에 추가하고 `?sensorType=LIDAR` 로 거르기
3. 404 를 `ResponseEntity` 대신 예외 + `@RestControllerAdvice` 로 처리해 보기 (헥사고날 버전의 `ApiExceptionHandler.kt` 참고)
4. H2 대신 PostgreSQL 로 바꾸기 — `application.yml` 의 datasource 만 바꾸면 코드는 그대로인지 확인 (헥사고날 버전의 `docker-compose.yml` 재사용)
5. 위가 다 되면 헥사고날 버전으로 돌아가서, 이 프로젝트에 포트(인터페이스)를 하나씩 끼워 넣는다고 생각하며 읽어 보기
