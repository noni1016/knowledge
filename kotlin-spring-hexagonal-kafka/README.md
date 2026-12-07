# Kotlin + Spring Boot + 헥사고날 + Kafka 토이프로젝트

백엔드 경험이 거의 없는 상태에서 **"Kotlin 으로 Spring 백엔드를 헥사고날 아키텍처로 짜고,
Kafka 로 데이터를 처리한다"** 를 한 번에 연습해보는 작은 프로젝트입니다.
백엔드를 처음 배운다고 가정하고 HTTP, DB, Spring 의 기본부터 설명합니다.
Node Express + MySQL 을 조금 써봤다면 군데군데 있는 **(Express 라면)** 메모를 참고하세요.

주제는 자율주행/로봇 MLOps 에 맞춰 **RecordingHub** 로 잡았습니다.
차량(로보택시)이 주행 중 남긴 센서 녹화 파일의 *메타데이터* 를 등록하면, Kafka 를 거쳐
품질 검사(학습 데이터로 써도 되는지)를 하고, 감사 로그를 남기는 서비스입니다.

```
 [HTTP POST /api/recordings]
          │
          ▼
  RecordingController ──▶ RegisterRecordingUseCase ──▶ DB 저장 (REGISTERED)
                                       │
                                       ▼  Kafka: recording.registered (key = recordingId)
               ┌───────────────────────┴──────────────────────┐
               ▼ group: recording-validator                   ▼ group: recording-audit
   RecordingValidatorListener                           AuditListener
      └▶ ValidateRecordingUseCase                          └▶ 감사 로그 저장
           └▶ QualityPolicy 로 검사 → VALIDATED / REJECTED
           └▶ Kafka: recording.validated ──────────────────▶ (audit 이 또 받음)

  처리 중 계속 실패하는 메시지 → recording.registered.dlt (Dead Letter Topic)
```

## 실행 방법 (Ubuntu 기준)

준비물: **JDK 21**, **Docker** (+ docker compose 플러그인). Gradle 은 설치할 필요 없습니다 (`./gradlew` 가 알아서 받음).

```bash
sudo apt install openjdk-21-jdk     # java -version 으로 21 확인
cd kotlin-spring-hexagonal-kafka

# 1) 테스트만 돌려보기 — Docker 없이도 됨 (내장 Kafka + H2 메모리 DB)
./gradlew test

# 2) 진짜 Kafka + PostgreSQL 띄우기
docker compose up -d
docker compose ps                    # kafka, postgres 가 (healthy) 인지 확인

# 3) 앱 실행 (8080 포트에 서버가 뜸)
./gradlew bootRun

# 4) 다른 터미널에서 전체 흐름 확인
bash scripts/demo.sh

# 5) Kafka UI 로 토픽/메시지/컨슈머 그룹 눈으로 보기
#    브라우저에서 http://localhost:8081

# 끝낼 때
docker compose down -v
```

`demo.sh` 를 돌리면 정상 녹화는 `VALIDATED`, 불량 녹화는 `REJECTED` 와 사유가 나오고,
감사 로그 4줄(등록 2 + 검증 2)이 쌓이는 걸 볼 수 있습니다.

## 구성

| 경로 | 계층 | 한 줄 요약 | 쉽게 말하면 |
|---|---|---|---|
| `domain/` | 도메인 | `Recording`, `QualityPolicy`, 도메인 이벤트. Spring/JPA/Kafka 를 전혀 모름 | 이 서비스의 규칙 그 자체 |
| `application/port/inbound/` | 인바운드 포트 | "밖에서 시킬 수 있는 일" 인터페이스 (`RegisterRecordingUseCase` 등) | 메뉴판 (주문 가능한 것 목록) |
| `application/port/outbound/` | 아웃바운드 포트 | "앱이 밖에 부탁하는 일" 인터페이스 (`RecordingStore`, `RecordingEventPublisher`) | 바깥에 보내는 요청서 양식 |
| `application/service/` | 애플리케이션 서비스 | 포트를 구현하고 순서만 조율. Spring 어노테이션 없음 | 주문을 받아 순서대로 처리하는 담당자 |
| `adapter/inbound/web/` | 인바운드 어댑터 | REST 컨트롤러, 요청/응답 DTO, 예외 → HTTP 변환 | HTTP 창구 |
| `adapter/inbound/kafka/` | 인바운드 어댑터 | Kafka 메시지를 받아 유스케이스 호출 (`@KafkaListener`) | Kafka 창구 |
| `adapter/outbound/persistence/` | 아웃바운드 어댑터 | JPA 엔티티 + Spring Data 로 `RecordingStore` 구현 | DB 저장 담당 |
| `adapter/outbound/kafka/` | 아웃바운드 어댑터 | `KafkaTemplate` 으로 이벤트 발행 | Kafka 발송 담당 |
| `adapter/kafka/contract/` | 공유 계약 | 토픽 이름, 컨슈머 그룹, 메시지 JSON 모양 | 보내는 쪽과 받는 쪽이 같이 보는 메시지 양식 |
| `config/` | 조립 | 서비스를 Bean 으로 등록, Kafka 토픽/에러 핸들러 설정 | 부품 조립 설명서 |

### 단계별 문서 (`docs/`)

처음이라면 번호 순서대로 읽고, 각 문서에 나오는 파일을 같이 열어보세요.

**GitHub 에서 코드만 볼 때**: [01번 문서 6절](docs/01-backend-and-spring-basics.md#6-요청-하나가-처리되는-길-따라가기)에
`POST /api/recordings` 요청 하나가 지나가는 파일을 순서대로 적어두었습니다. 그 순서로 파일을 열면 전체 흐름이 보입니다.
코드는 모두 `src/main/kotlin/com/example/recordinghub/` 아래에 있습니다.

| 문서 | 내용 |
|---|---|
| [01. 백엔드와 Spring Boot 기초](docs/01-backend-and-spring-basics.md) | HTTP 요청/응답, DB, Kotlin 최소 문법, 어노테이션, Bean 과 의존성 주입, 요청 하나가 지나가는 파일 순서 |
| [02. 헥사고날 아키텍처는 왜 쓰나](docs/02-hexagonal-architecture.md) | 레이어드 구조의 문제, 포트와 어댑터, 의존성 방향 |
| [03. 도메인 계층](docs/03-domain-layer.md) | `Recording` 의 상태 전이, value class, sealed class, 도메인 이벤트 |
| [04. 애플리케이션 계층과 포트](docs/04-application-layer-and-ports.md) | 유스케이스 인터페이스, 서비스에 Spring 을 안 붙이는 이유, 멱등성 |
| [05. 어댑터: Web 과 DB](docs/05-adapters-web-and-db.md) | 컨트롤러, DTO 분리, JPA 엔티티 ↔ 도메인 변환 |
| [06. Kafka 기초 개념](docs/06-kafka-basics.md) | 토픽, 파티션, key, 오프셋, 컨슈머 그룹을 그림으로 |
| [07. 이 프로젝트의 Kafka](docs/07-kafka-in-this-project.md) | 프로듀서/컨슈머 코드, 에러 핸들러, DLT, docker-compose 리스너 설정 |
| [08. 테스트 전략](docs/08-testing.md) | 도메인 → 가짜 어댑터 → ArchUnit → 내장 Kafka E2E 4단계 |
| [09. 실습 과제](docs/09-exercises.md) | 직접 기능을 추가해보며 구조를 체득하는 과제 모음 |

## 기억이 흐릿할 때 특히 다시 볼 것

- **의존성은 안쪽으로만 (02번)**: `adapter → application → domain`. 도메인은 아무것도 import 하지 않습니다.
  헷갈리면 `HexagonalArchitectureTest` 를 보세요. 이 규칙을 코드로 강제하고 있습니다.
- **포트는 인터페이스, 어댑터는 구현 (04, 05번)**: 서비스는 `RecordingStore` 만 알고,
  그게 JPA 인지 메모리인지는 `config/ApplicationConfig` 에서 Spring 이 끼워 넣을 때 결정됩니다.
  그래서 테스트에서는 `InMemoryRecordingStore` 로 바꿔 끼울 수 있습니다.
- **컨슈머 그룹 (06번)**: 그룹이 다르면 같은 메시지를 *각자* 받고, 그룹이 같으면 *나눠서* 받습니다.
  validator 와 audit 이 같은 `recording.registered` 를 둘 다 받는 이유입니다.
- **key = recordingId (07번)**: 같은 key 는 같은 파티션 → 한 녹화의 이벤트 순서가 보장됩니다.
- **Kafka 는 최소 한 번 전달 (04, 07번)**: 같은 메시지가 두 번 올 수 있으니 컨슈머 쪽 처리를 멱등하게 만듭니다
  (`RecordingService.validate` 의 "이미 처리됐으면 그냥 리턴").
- **Spring Boot 4 / Jackson 3 함정**: 스타터 이름이 `spring-boot-starter-webmvc`, `-kafka` 로 바뀌었고,
  Jackson 패키지가 `com.fasterxml.jackson` → `tools.jackson` 으로 바뀌었습니다. 예전 블로그 글을 그대로 따라 하면 import 가 안 맞습니다.

## 다음에 더 해볼만한 것

- **Outbox 패턴**: 지금은 "DB 저장 후 Kafka 발행"이라 그 사이에 앱이 죽으면 이벤트가 사라집니다.
  이벤트를 같은 DB 트랜잭션으로 outbox 테이블에 쓰고 따로 발행하는 방식으로 바꿔보기 (07번 문서 참고).
- **Flyway** 로 DB 스키마 마이그레이션 관리 (지금은 `ddl-auto: update`).
- **Testcontainers** 로 진짜 PostgreSQL/Kafka 컨테이너를 띄워서 통합 테스트하기.
- 앱 인스턴스를 2개 띄워서(`--server.port=8082`) 같은 그룹이 파티션을 나눠 갖는 것 확인하기.
- 품질 검사 통과한 녹화를 모아 "학습 데이터셋 버전"을 만드는 `dataset.created` 이벤트 추가 → MLOps 파이프라인과 연결.
