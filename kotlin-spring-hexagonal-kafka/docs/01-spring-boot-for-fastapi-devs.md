# 01. FastAPI 개발자를 위한 Spring Boot 기초

Spring 코드가 낯선 이유는 대부분 "어노테이션이 뭘 하는지 안 보여서"입니다.
FastAPI 에서 이미 아는 개념에 하나씩 대응시켜 보면 생각보다 단순합니다.

## 1. 한눈에 보는 대응표

| FastAPI / Python | Spring Boot / Kotlin | 이 프로젝트 파일 |
|---|---|---|
| `pyproject.toml`, `requirements.txt` | `build.gradle.kts` | `build.gradle.kts` |
| `pip install` | `./gradlew build` (의존성 자동 다운로드) | |
| `uvicorn main:app --reload` | `./gradlew bootRun` | |
| `app = FastAPI()` | `@SpringBootApplication` + `runApplication<...>()` | `RecordingHubApplication.kt` |
| `APIRouter(prefix=...)` | `@RestController` + `@RequestMapping` | `RecordingController.kt` |
| `@router.post("")` | `@PostMapping` | |
| 경로 파라미터 `item_id: str` | `@PathVariable id: String` | |
| 쿼리 파라미터 `status: str \| None = None` | `@RequestParam(required = false) status: RecordingStatus?` | |
| Pydantic `BaseModel` | Kotlin `data class` + `@field:NotBlank` 등 | `RecordingDtos.kt` |
| `Depends(get_service)` | **생성자 주입** (Spring 이 알아서 넣어줌) | 모든 `@Component` |
| 의존성 함수 `def get_service(): ...` | `@Bean` 메서드 | `config/ApplicationConfig.kt` |
| `@app.exception_handler(Exc)` | `@RestControllerAdvice` + `@ExceptionHandler` | `ApiExceptionHandler.kt` |
| `.env` / `pydantic-settings` | `application.yml` (+ 환경변수로 덮어쓰기) | `src/main/resources/application.yml` |
| SQLAlchemy 모델 | JPA `@Entity` | `RecordingJpaEntity.kt` |
| SQLAlchemy 세션 + CRUD 함수 | Spring Data `JpaRepository` | `SpringDataRepositories.kt` |
| pytest | JUnit 5 (`@Test`) | `src/test/...` |
| `TestClient(app)` | `MockMvc` | `RecordingFlowIntegrationTest.kt` |

## 2. Bean 과 DI (의존성 주입)

FastAPI:

```python
def get_store() -> RecordingStore:
    return SqlRecordingStore(SessionLocal())

@router.post("")
def register(req: Req, store: RecordingStore = Depends(get_store)):
    ...
```

Spring:

```kotlin
@Component                              // "이 클래스 하나 만들어서 보관해줘" (= Bean 등록)
class RecordingPersistenceAdapter(...) : RecordingStore

@RestController
class RecordingController(
    private val registerRecordingUseCase: RegisterRecordingUseCase,   // 생성자 파라미터 = Depends
)
```

- **Bean** = Spring 이 앱 시작 시 만들어서 들고 있는 객체. 기본은 앱 전체에 1개(싱글톤).
- Spring 은 생성자 파라미터 *타입*을 보고 "그 타입의 Bean" 을 찾아서 넣어줍니다.
  `RegisterRecordingUseCase` 타입을 요구하면, 그 인터페이스를 구현한 `RecordingService` Bean 이 들어갑니다.
- Bean 을 등록하는 방법은 두 가지입니다.
  1. 클래스에 `@Component` / `@RestController` / `@Configuration` 을 붙인다 → 자동 스캔으로 등록
  2. `@Configuration` 클래스 안에 `@Bean` 메서드를 만든다 → 직접 만들어서 등록

이 프로젝트는 **어댑터는 1번**, **애플리케이션 서비스는 2번**으로 등록합니다.
왜 나눴는지는 04번 문서에서 설명합니다.

## 3. Kotlin 문법 최소한

| Kotlin | Python 으로 읽으면 |
|---|---|
| `val x = 1` / `var y = 2` | 재할당 불가 변수 / 재할당 가능 변수 |
| `fun f(a: Int): String` | `def f(a: int) -> str` |
| `String?` | `Optional[str]` (null 가능) |
| `x ?: default` | `x if x is not None else default` |
| `x?.foo()` | `x.foo() if x is not None else None` |
| `data class P(val a: Int)` | `@dataclass(frozen=True) class P: a: int` |
| `object Foo { const val A = "a" }` | 모듈 수준 상수 |
| `companion object { fun of() }` | `@classmethod` / `@staticmethod` |
| `when (x) { is A -> ...; is B -> ... }` | `match x: case A(): ...` |
| `require(cond) { "msg" }` | `if not cond: raise ValueError("msg")` |
| `check(cond) { "msg" }` | `if not cond: raise RuntimeError("msg")` (상태 오류) |
| `listOf(1,2).map { it * 2 }` | `[x * 2 for x in [1, 2]]` |

## 4. 프로젝트 실행 흐름

1. `./gradlew bootRun` → `main()` 실행
2. `@SpringBootApplication` 이 `com.example.recordinghub` 아래를 스캔해서 Bean 들을 모두 만든다
3. `application.yml` 을 읽어 DB 접속, Kafka 접속을 자동 설정한다 (auto-configuration)
4. 내장 웹서버(Tomcat)가 8080 포트로 뜨고, `@KafkaListener` 들이 Kafka 구독을 시작한다

FastAPI 는 "명시적으로 다 적는" 쪽이고 Spring Boot 는 "관례대로 두면 자동으로 해주는" 쪽입니다.
자동이라 편하지만 처음엔 마법처럼 보이니, 막히면 **"이 어노테이션이 Bean 을 등록하나? 주입받나?"** 만 먼저 따져보세요.

## 기억이 흐릿할 때 다시 볼 것

- 생성자 파라미터 = `Depends`. 타입으로 찾아서 넣어준다.
- `@Component` 계열은 자동 등록, `@Bean` 은 수동 등록.
- 설정은 `application.yml`, 환경변수 `SPRING_KAFKA_BOOTSTRAP_SERVERS` 처럼 대문자+언더스코어로 덮어쓴다.
