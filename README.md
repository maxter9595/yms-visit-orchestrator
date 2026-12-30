# YMS Visit Orchestrator

[![CI](https://github.com/maxter9595/yms-visit-orchestrator/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/maxter9595/yms-visit-orchestrator/actions/workflows/ci.yml)

Репозиторий: https://github.com/maxter9595/yms-visit-orchestrator

Событийный сервис управления транспортными визитами на распределительный центр (РЦ).
Управляет жизненным циклом визита: предзапись → приезд → очередь → шлагбаум → двор →
док → погрузка/разгрузка → выезд.

- **Backend**: Spring Boot 3, Java 21, Maven, PostgreSQL 16, Flyway, Kafka, Redis,
  JWT/RBAC, Bucket4j, Resilience4j, Micrometer/Prometheus/Grafana, Testcontainers 1.21.4.
- **Frontend**: опционален (одна страница визуализации генплана, Next.js 15 + React 19).
- **Style**: Modular Monolith + Event-Driven + Clean Architecture (упрощённо).

---

## Platform

Часть платформы YMS (монорепа-план: `orchestrator + gateway + assistant + infra`):

| Репозиторий | Роль |
|-------------|------|
| [yms-knowledge-assistant](https://github.com/maxter9595/yms-knowledge-assistant) | RAG-ассистент по базе знаний — отвечает на вопросы о домене Orchestrator |
| [rate-limited-api-gateway](https://github.com/maxter9595/rate-limited-api-gateway) | шлюз с rate limiting (Bucket4j + Redis), проксирует в Orchestrator |
| [yms-platform-infra](https://github.com/maxter9595/yms-platform-infra) | IaC: Terraform + Helm + ArgoCD + CI/CD |

---

## Быстрый старт

```bash
# 1. Всё сразу (PostgreSQL, Kafka, Redis, backend, Prometheus, Grafana)
docker compose up --build

# 2. Или бэкенд локально (нужны поднятые PostgreSQL, Kafka, Redis)
docker compose up -d postgres zookeeper kafka redis
cd backend && ./mvnw spring-boot:run

# 3. Тесты (нужен Docker для Testcontainers)
cd backend && ./mvnw test

# 4. Нагрузочный тест (при поднятом бэкенде)
k6 run k6/load-test.js
```

> `./mvnw` — обёртка Maven (скачивает Maven при первом запуске); используйте её вместо `mvn`. Файл `mvnw` помечен executable (`100755`) в Git.

Эндпоинты:

| URL | Назначение |
|-----|-----------|
| `http://localhost:8080/api/visits` | REST API (JWT, см. Security) |
| `http://localhost:8080/api/visits/stream` | SSE-стрим статусов |
| `http://localhost:8080/api/yard` | конфигурация генплана |
| `http://localhost:8080/api/auth/login` | JWT-логин |
| `http://localhost:8080/swagger-ui.html` | OpenAPI / Swagger UI |
| `http://localhost:8080/actuator/prometheus` | метрики для Prometheus |
| `http://localhost:3000` | Grafana (admin/admin) |
| `http://localhost:9090` | Prometheus |

Пользователи: `admin` / `operator` / `viewer` (пароль = логин).

---

## Модель домена

| Сущность | Поля | Примечание |
|----------|------|-----------|
| `Visit` | id, vehicle_id, driver_name, status, slot_id, dock_id, created_at, updated_at, **@Version** | агрегат |
| `Dock` | id, name, status (FREE/OCCUPIED), **@Version** | оптимистичная блокировка |
| `Gate` | id, name, type (ENTRY/EXIT), status (OPEN/CLOSED) | шлагбаум |
| `YardSlot` | id, time_from, time_to, status (FREE/BOOKED/EXPIRED), dock_id | тайм-слот двора |
| `OutboxEvent` | id, aggregate_type, aggregate_id, event_type, payload (JSONB), created_at, published_at | transactional outbox |
| `ProcessedShipment` | id, shipment_id (unique), visit_id, processed_at | идемпотентность входящих TMS-событий |
| `IdempotencyKey` | id, idempotency_key (unique), response_body, created_at | идемпотентность POST /api/visits |

## FSM визита

```mermaid
stateDiagram-v2
    [*] --> CREATED
    CREATED --> SCHEDULED
    CREATED --> REJECTED
    CREATED --> EXPIRED
    SCHEDULED --> QUEUED
    SCHEDULED --> REJECTED
    SCHEDULED --> EXPIRED
    QUEUED --> AT_GATE
    QUEUED --> REJECTED
    QUEUED --> EXPIRED
    AT_GATE --> IN_YARD
    IN_YARD --> AT_DOCK
    AT_DOCK --> LOADING
    LOADING --> DEPARTED
    DEPARTED --> [*]
    REJECTED --> [*]
    EXPIRED --> [*]
```

Реализация: `VisitStateMachine` (Map `<Status, Set<Status>>`), валидация в `VisitService`.

## Поток «визит с отказом TMS»

```mermaid
sequenceDiagram
    autonumber
    actor C as Client
    participant Y as YMS Visit Orchestrator
    participant DB as PostgreSQL
    participant K as Kafka
    participant T as TMS

    C->>Y: POST /api/visits
    Y->>DB: insert Visit(CREATED) + outbox(VisitStatusChanged)
    Y-->>C: 201 Visit

    loop OutboxPublisher (fixedDelay=1000ms)
        Y->>DB: select unpublished
        Y->>K: publish tms.visit.events (VisitStatusChanged=CREATED)
        Y->>DB: mark published
    end

    K->>T: VisitStatusChanged(CREATED)
    T->>K: tms.trip.events { type: TRIP_REJECTED, shipmentId, visitId }
    K->>Y: @KafkaListener(tms.trip.events)
    Y->>DB: processed_shipment (idempotent by shipmentId)
    Y->>DB: Visit: CREATED -> REJECTED + outbox(VisitStatusChanged=REJECTED)
    Note over Y,T: повторная доставка того же shipmentId игнорируется
```

## Инварианты и ссылки на тесты

| # | Инвариант | Где проверяется | Тест |
|---|-----------|-----------------|------|
| 1 | Нельзя два ТС в одном доке | `DockAssignmentService` (`@Version` на `Dock` + проверка `OCCUPIED`) | `DockConcurrencyTest.assignSameDockConcurrentlyOnlyOneSucceeds`, `DockConcurrencyTest.optimisticLockDetectsConcurrentModification` |
| 2 | Нельзя выехать без закрытия визита | FSM: `LOADING -> DEPARTED` — единственное ребро в `DEPARTED` | `VisitStateMachineTest.forbidsDepartingWithoutClosingVisit` |
| 3 | Нельзя открыть шлагбаум без валидного слота | `VisitService.validateSlotForGate` (`slotId != null` + `YardSlot.BOOKED`) | Unit-покрытие FSM — в `VisitStateMachineTest`; сервисная ветка (`validateSlotForGate` → 409) не покрыта отдельным тестом — можно расширить `@SpringBootTest`-кейсом в `OutboxIntegrationTest` |
| 4 | Переходы только по разрешённым рёбрам | `VisitStateMachine.validateTransition` | `VisitStateMachineTest.*` |

> Инвариант 3 проверяется на уровне сервиса (`validateSlotForGate` бросает
> `InvalidSlotException` → 409). Unit-покрытие FSM — в `VisitStateMachineTest`;
> сервисный путь легко расширить отдельным `@SpringBootTest`-кейсом в
> `OutboxIntegrationTest` (создать визит без слота → `schedule` → `arrive` → `gate/open` → 409).

## Конкурентность

- **Оптимистичная блокировка** (`@Version`) на `Dock` и `Visit`.
- При конфликте Spring транслирует `OptimisticLockException` →
  `ObjectOptimisticLockingFailureException` → `GlobalExceptionHandler` → **409**.
- Тест на гонку запускает два параллельных `dockAssign` на один док и проверяет
  «ровно один успех, один 409». Детерминированный кейс (`optimisticLockDetectsConcurrentModification`)
  двумя транзакциями показывает, что **без** `@Version` случился бы lost update.

## Kafka + Transactional Outbox

- **Outbox**: изменение статуса и `OutboxEvent` пишутся в одной транзакции
  (`VisitService.applyTransition`). `OutboxPublisher` (`@Scheduled(fixedDelay=1000)`)
  публикует неотправленные события в `tms.visit.events`.
- **Inbound**: `TmsEventConsumer` слушает `tms.trip.events`, обрабатывает идемпотентно по
  `shipmentId` (`ProcessedShipment`), вызывает `schedule`/`reject`.
- **Retry + DLQ**: `KafkaConfig` — `DefaultErrorHandler` + `DeadLetterPublishingRecoverer`
  + `ExponentialBackOff` (1s, 2s, 4s, 8s, 16s, 32s, максимум 60s). Необрабатываемые
  сообщения уходят в `tms.trip.events.DLT`.

## Observability

| Метрика | Тип | Prometheus-имя | Назначение |
|---------|-----|----------------|-----------|
| `visit_queue_wait_time` | Timer | `visit_queue_wait_time_seconds_*` | время в очереди (QUEUED → AT_GATE) |
| `dock_assignment_latency` | Timer | `dock_assignment_latency_seconds_*` | время назначения дока (IN_YARD → AT_DOCK) |
| `visit_error_rate` | Counter | `visit_error_rate_total` | счётчик ошибок (409/500) |
| `visits_total` | Counter | `visits_total` | общее число визитов |
| `outbox_pending` | Gauge | `outbox_pending` | неопубликованные outbox-события |
| `rate_limit_rejected_total` | Counter | `rate_limit_rejected_total` | число отказов rate-limiter (429) |

Grafana-дашборд (`grafana/dashboards/yms-dashboard.json`) содержит графики по всем
метрикам и алерты:

- `rate(visit_error_rate_total[5m]) > 0.05` — высокая частота ошибок;
- `outbox_pending > 100` — отставание outbox.

Grafana-дашборд содержит панель **Rate Limit Rejections** (`sum(rate(rate_limit_rejected_total[5m]))`) + алерт `> 1 req/sec`.

## Security (JWT + RBAC)

- `POST /api/auth/login` — Access (2 ч) + Refresh (7 дн) JWT; `POST /api/auth/refresh` — обновление пары.
- In-memory пользователи (`UserDetailsServiceImpl`): `admin` (ROLE_ADMIN), `operator`
  (ROLE_OPERATOR), `viewer` (ROLE_VIEWER), пароли BCrypt.
- `JwtAuthenticationFilter` читает `Authorization: Bearer`, `SecurityConfig` — STATELESS,
  CSRF off, `AuthenticationEntryPoint` (401), `AccessDeniedHandler` (403).

| Эндпоинт | Роль |
|----------|------|
| `dock/assign`, `depart` | `ADMIN` |
| `gate/open`, `enter`, `loading/start` | `OPERATOR` |
| `GET /api/visits`, `GET /api/visits/{id}` | `ADMIN` / `OPERATOR` / `VIEWER` |
| `POST /api/visits`, `schedule`, `arrive` | `ADMIN` / `OPERATOR` |
| `/api/auth/**`, `/api/yard`, `/api/visits/stream`, `/actuator/health|prometheus` | public |

> `/api/visits/stream` открыт, т.к. нативный `EventSource` не умеет слать заголовки
> (см. «Real-time»). Для строгой авторизации SSE — токен в query-параметре или fetch-based SSE.

Тесты: `SecurityIntegrationTest` (401 без токена, 403 для viewer, 404 для admin на несуществующем визите, login, `viewerCanListVisits` — успешный список для viewer).

## Real-time (SSE)

`GET /api/visits/stream` — `SseEmitter` (timeout 30 мин). `VisitService` публикует
`VisitStatusChangedEvent` при каждом изменении статуса; `VisitSseController`
(`@TransactionalEventListener(AFTER_COMMIT)`) рассылает `{visitId, status}` всем
активным emitter'ам. На фронте — `EventSource` с fallback на polling (3 с).

**SSE vs WebSocket vs polling:**

| Механизм | Протокол | Плюсы | Минусы |
|----------|----------|-------|--------|
| Polling | HTTP | просто, работает везде | лишние запросы, задержка |
| SSE | HTTP/1.1 | one-way push, авто-reconnect, проще WS | только server→client |
| WebSocket | TCP upgrade | full-duplex, минимум накладных | сложнее (proxy/sticky), двунаправленность не нужна |

Для «толкать статусы на генплан» достаточно SSE (one-way). WS оправдан при
двустороннем канале; polling — дешёвый fallback.

## Idempotency

`POST /api/visits` требует заголовок `Idempotency-Key`. `IdempotencyService` делает
атомарный `RedisTemplate.opsForValue().setIfAbsent(key, "PENDING")`: первый запрос
обрабатывается, повтор с тем же ключом → **409** (визит не дублируется). Ответ
сохраняется в Redis и в таблице `idempotency_keys` (Flyway V4) для аудита.

## Rate Limiting

`RateLimitFilter` (Bucket4j + Redis): token bucket 100 req/мин на пользователя
(ключ — JWT `userId`, для анонимных — IP). При превышении — **429** + `Retry-After`
+ `X-RateLimit-Remaining`, метрика `rate_limit_rejected_total`. Настройка —
`yms.rate-limit.*` / env `YMS_RATE_LIMIT_*`.

**Token bucket vs sliding window vs fixed window:**

- **Fixed window** — прост, но «ступенька» на границе окна (burst до 2x).
- **Sliding window** — точнее, но дороже (хранит timestamp'ы каждого запроса).
- **Token bucket** — плавный refill, допускает кратковременный burst, дёшево в Redis
  (Lua-скрипт) — выбран для пет-проекта.

> Для чисто нагрузочного прогона k6 поднимите лимит (`YMS_RATE_LIMIT_CAPACITY`) или
> отключите (`YMS_RATE_LIMIT_ENABLED=false`) — иначе лимитер честно отдаёт 429.

## OpenAPI

Swagger UI — `http://localhost:8080/swagger-ui.html`, JSON — `/v3/api-docs`
(springdoc 2.x). На эндпоинтах — `@Operation`/`@ApiResponse`, в `OpenApiConfig` —
bearer-схема (кнопка «Authorize» в Swagger UI).

## CI/CD

CI: GitHub Actions (`.github/workflows/ci.yml`). Node 22, `npm ci`, Maven Wrapper (`./mvnw`).
Шаги: `./mvnw test` (backend) + JaCoCo-артефакт, `npm ci && npm test && npm run build`
(frontend), `docker compose config -q` (валидация compose). Кэши: Maven (`~/.m2`), npm (`package-lock.json`).

Testcontainers 1.21.4 — совместимость с Docker 29 (API 1.44+); GitHub Actions `ubuntu-latest` требует API ≥ 1.40.

**Maven Central mirror:** `backend/.mvn/wrapper/maven-wrapper.properties` использует Google Maven Central mirror (`maven-central.storage-download.googleapis.com`) — обход rate limiting (HTTP 429) на `repo.maven.apache.org` в GitHub Actions.

## Coverage (JaCoCo)

```bash
cd backend && ./mvnw test       # генерирует отчёт
# отчёт: backend/target/site/jacoco/index.html
```

`jacoco-maven-plugin` настроен на `prepare-agent` + `report` (фаза `test`) и `check`
(фаза `verify`, пороги LINE ≥ 0.60 / BRANCH ≥ 0.40). `mvn test` только генерирует отчёт;
`mvn verify` дополнительно проверяет пороги покрытия. В CI отчёт загружается как артефакт.

Текущее покрытие: **LINE 76.2% / BRANCH 58.4%** (49 тестов, по `target/site/jacoco/index.html`).

## Security (Next.js)

Next.js обновлён до патченной версии `15.1.11` (устраняет CVE-2025-66478).

## Trade-offs

1. **Оптимистичная блокировка, а не distributed lock (Redis).**
   Распределённый лок — координация через внешний компонент (Redis/etcd), доп. точка
   отказа, накладные расходы на взятие/освобождение и риск забытого лока. Оптимистичная
   блокировка не требует инфраструктуры, работает внутри БД (`WHERE version = ?`),
   а конфликты редки для сценария «назначение дока». Проигрыш — при высокой контенции
   много откатов; здесь это не так (доков >> одновременных запросов на один док).

2. **Transactional Outbox, а не прямой publish.**
   Прямой `kafkaTemplate.send` в той же транзакции, что и запись в БД, даёт «двойную
   запись» (dual-write) без атомарности: если БД закоммитилась, а Kafka-отправка упала
   (или наоборот), теряем событие. Outbox делает запись события частью той же БД-транзакции,
   а отдельный poller гарантирует at-least-once доставку. Цена — небольшая задержка доставки
   и необходимость идемпотентных консьюмеров.

3. **Modular Monolith, а не микросервисы.**
   Один деплой-артефакт, чёткие модули (`domain`, `repository`, `service`, `api`,
   `integration`, `config`) и событийная интеграция через Kafka. Для пет-проекта это
   даёт простоту эксплуатации, транзакционность и лёгкий рефакторинг в сторону
   микросервисов позже (границы уже очерчены outbox-контрактом). Микросервисы на таком
   объёме дали бы только сетевые/операционные накладные расходы.

## k6-метрики

`k6/load-test.js` — constant-arrival-rate, полный happy-path сценарий. Пороги:

- `http_req_duration` p95 < 500 мс;
- `http_req_failed` < 1%;
- `visit_flow_latency` (end-to-end) p95 < 2 с.

Плюс счётчик `visits_completed` для оценки throughput.

## Структура

```
yms-visit-orchestrator/
├── backend/
│   ├── pom.xml
│   ├── Dockerfile
│   └── src/main/java/com/yms/orchestrator/
│       ├── YmsOrchestratorApplication.java
│       ├── domain/        (Visit, VisitStatus, Dock, Gate, YardSlot, OutboxEvent, ProcessedShipment, IdempotencyKey)
│       ├── repository/    (JpaRepository-интерфейсы)
│       ├── service/       (VisitService, VisitStateMachine, DockAssignmentService, OutboxPublisher, IdempotencyService)
│       ├── api/           (VisitController, VisitSseController, YardController, dto/, GlobalExceptionHandler)
│       ├── integration/   (TmsEventConsumer, GateController, GateAdapter, TripEvent)
│       ├── security/      (SecurityConfig, JwtService, JwtAuthenticationFilter, UserDetailsServiceImpl, AuthController, RateLimitFilter)
│       ├── event/         (VisitStatusChangedEvent)
│       ├── exception/     (доменные исключения)
│       └── config/        (KafkaConfig, MetricsConfig, SchedulingConfig, RateLimitConfig, YardProperties, OpenApiConfig)
│   └── src/main/resources/
│       ├── application.yml
│       └── db/migration/  (V1__init.sql, V2__outbox.sql, V3__processed_shipment.sql, V4__idempotency_keys.sql)
├── frontend/              (опционален, см. frontend/README.md)
├── grafana/               (provisioning + дашборд)
├── k6/load-test.js
├── docker-compose.yml
├── prometheus.yml
└── README.md
```

## Границы системы

Управляет жизненным циклом визита, интегрируется с TMS через Kafka (исходящие
`VisitStatusChanged`, входящие «рейс отправлен/отклонён»), предусматривает интеграцию
WMS/SAP/1C через тот же outbox-контракт (заглушки-адаптеры), управляет шлагбаумами
через `GateAdapter` (мок, состояние в БД + абстракция `GateController` для реального
контроллера).

**Не делает**: не управляет товарами внутри склада (WMS), не управляет рейсами и
маршрутами (TMS), не интегрируется с реальным оборудованием, не реализует все
1С-обмены.
