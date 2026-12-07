# 05. 어댑터: Web 과 DB (`adapter/inbound/web`, `adapter/outbound/persistence`)

## 1. 웹 어댑터 (인바운드)

```kotlin
@RestController
@RequestMapping("/api/recordings")
class RecordingController(
    private val registerRecordingUseCase: RegisterRecordingUseCase,
    private val getRecordingQuery: GetRecordingQuery,
) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun register(@Valid @RequestBody request: RegisterRecordingRequest): RecordingResponse =
        RecordingResponse.from(registerRecordingUseCase.register(request.toCommand()))
}
```

줄마다 풀어 쓰면:

- `@RestController`: 이 클래스는 HTTP 요청을 받는다. 함수가 돌려준 객체는 JSON 으로 바꿔서 응답한다.
- `@RequestMapping("/api/recordings")` + `@PostMapping`: `POST /api/recordings` 요청이 오면 `register()` 를 실행한다.
- `@ResponseStatus(HttpStatus.CREATED)`: 성공하면 상태 코드 201 로 응답한다.
- `@Valid @RequestBody request: RegisterRecordingRequest`: 요청 본문 JSON 을 `RegisterRecordingRequest` 객체로 바꾸고, 검증 규칙을 검사해서 넣어준다.
- 생성자의 `registerRecordingUseCase`: Spring 이 넣어준 서비스 (01번 4-2절).

**(Express 라면)** `router.post("/", (req, res) => res.status(201).json(...))` 와 하는 일이 같습니다.
JSON 파싱(`express.json()`), 입력 검사, 상태 코드 지정을 꼬리표로 처리한다는 점만 다릅니다.

컨트롤러가 하는 일은 딱 세 가지입니다.

1. HTTP 요청 → `Command` 로 번역 (`request.toCommand()`)
2. 유스케이스 호출
3. 도메인 결과 → 응답 DTO 로 번역 (`RecordingResponse.from(...)`)

### DTO 를 왜 따로 두나

`Recording` 도메인 객체를 그대로 JSON 으로 내보내면, 도메인에 필드 하나 추가할 때마다 API 응답이 바뀝니다.
API 는 외부와의 약속이라 도메인과 다른 속도로 바뀌어야 합니다.
또 도메인에는 있지만 밖에 보여주면 안 되는 값이 생길 수도 있습니다. 그래서 "밖에 보여줄 모양"을 따로 정의합니다.

### 입력 검증은 두 군데에서

- `@field:NotBlank`, `@field:Min(0)` (DTO): **형식** 검증. 빈 문자열, 음수 → 400.
- `Recording.register()` 의 `require` (도메인): **규칙** 검증. 어떤 입구로 들어와도 반드시 적용됨.

### 예외 → HTTP 상태 코드

`ApiExceptionHandler` 가 번역합니다. 도메인/애플리케이션은 "404" 라는 개념을 모릅니다.

| 예외 | HTTP |
|---|---|
| `RecordingNotFoundException` | 404 |
| `IllegalArgumentException` (require 실패, 잘못된 UUID) | 400 |
| `IllegalStateException` (check 실패) | 409 |
| `@Valid` 실패 | 400 (Spring 기본) |

응답 형식은 표준 `ProblemDetail`(RFC 9457) 입니다.

## 2. 영속성 어댑터 (아웃바운드)

세 파일이 한 세트입니다.

| 파일 | 역할 |
|---|---|
| `RecordingJpaEntity.kt` | 테이블 모양. 필드 하나 = 컬럼 하나 |
| `SpringDataRepositories.kt` | SQL 을 자동으로 만들어주는 인터페이스 |
| `RecordingPersistenceAdapter.kt` | 포트 구현 + 도메인 ↔ 엔티티 변환 |

### JPA 가 뭘 대신해 주나

**(Express + MySQL 이라면)** 이렇게 SQL 을 직접 썼을 거예요.

```js
await db.query("INSERT INTO recordings (id, vehicle_id, status) VALUES (?, ?, ?)", [id, vehicleId, status]);
const [rows] = await db.query("SELECT * FROM recordings WHERE id = ?", [id]);
```

JPA 는 `@Entity` 가 붙은 클래스를 보고 이런 SQL 을 대신 만들어 줍니다.
`repository.save(entity)` 를 부르면 INSERT(없으면) 또는 UPDATE(있으면)가, `repository.findById(id)` 를 부르면 SELECT 가 실행됩니다.
DB 의 행(row) 을 객체로, 객체를 행으로 바꿔주는 이런 도구를 **ORM** 이라고 부릅니다.

### Spring Data JPA 의 "메서드 이름 쿼리"

```kotlin
interface RecordingJpaRepository : JpaRepository<RecordingJpaEntity, UUID> {
    fun findAllByStatusOrderByRegisteredAtDesc(status: RecordingStatus): List<RecordingJpaEntity>
}
```

구현을 안 써도 Spring 이 메서드 이름을 해석해서
`SELECT * FROM recordings WHERE status = ? ORDER BY registered_at DESC` 를 만들어 줍니다.
`save`, `findById` 는 `JpaRepository` 에 기본으로 있습니다.

### JPA 엔티티와 도메인을 왜 나누나

JPA 는 "인자 없는 생성자", "`var` 필드", "프록시를 위한 open 클래스" 같은 요구사항이 있습니다
(`build.gradle.kts` 의 `kotlin("plugin.jpa")` 가 이걸 자동으로 맞춰줍니다).
이걸 도메인 `Recording` 에 퍼뜨리면 `private set` 같은 보호 장치를 쓸 수 없게 됩니다.
그래서 어댑터 안에서 `toEntity()` / `toDomain()` 로 변환합니다.

반려 사유 리스트를 줄바꿈으로 이어 붙여 한 컬럼에 저장하는 것도 "DB 사정"이라 어댑터 안에만 있습니다.

### 테이블은 누가 만드나

`application.yml` 의 `spring.jpa.hibernate.ddl-auto: update` 가 앱 시작 시 엔티티를 보고 테이블을 만들어 줍니다.
학습용으로는 편하지만, 실무에서는 Flyway/Liquibase 로 마이그레이션 SQL 을 버전 관리합니다
(테이블 변경 이력을 SQL 파일로 남겨두고 순서대로 적용하는 도구).

PostgreSQL 에 직접 들어가서 보고 싶으면:

```bash
docker exec -it recordinghub-postgres psql -U recordinghub -d recordinghub
\dt
select id, status, reject_reasons from recordings;
```

## 기억이 흐릿할 때 다시 볼 것

- 컨트롤러는 번역만. 비즈니스 판단이 들어가면 잘못된 것.
- 요청 DTO → Command → 도메인 → 응답 DTO. 경계마다 모양이 바뀐다.
- JPA 엔티티는 어댑터 내부 사정. 서비스는 `RecordingStore` 만 본다.
