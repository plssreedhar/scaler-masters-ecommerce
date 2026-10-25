# CLAUDE.md — Scaler Masters Project: E-commerce Microservices Backend

## Context
MSc CS (Scaler Neovarsity / Woolf, Backend Specialization) capstone. Deadline: **2026-11-01**.
The code AND the 40+ page report are both graded. Every change should leave material for the report
(diagrams, schema, decisions, benchmarks) in `docs/`.

Source docs: PRD + HLD (`docs/prd-scoped.md`), report template structure (`report/outline.md`).

## Stack (do not change without an ADR in docs/adr/)
- Java 21, Spring Boot 3.5.x, Maven multi-module (parent `pom.xml` at root)
- Spring Web, Spring Data JPA, Spring Security (JWT), Spring Kafka, Spring Data Redis, Spring Validation
- MySQL 8.4 — **one database per service** (`user_db`, `product_db`, `order_db`, `payment_db`)
- Redis 7 — product read cache + cart storage
- Kafka (KRaft, single broker locally) — async events between services
- Flyway for schema migrations (never `ddl-auto=update`)
- springdoc-openapi for Swagger UI on every service
- Testing: JUnit 5, Mockito, Testcontainers for integration tests
- Local infra: `docker compose up -d` (see `docker-compose.yml`)

## Services and ports
| Service              | Port | DB          | Notes                                   |
|----------------------|------|-------------|-----------------------------------------|
| api-gateway          | 8080 | —           | Spring Cloud Gateway, JWT validation    |
| user-service         | 8081 | user_db     | register, login (JWT), profile, reset   |
| product-service      | 8082 | product_db  | catalog, categories, search, Redis cache|
| order-service        | 8083 | order_db    | cart (Redis), checkout, order history   |
| payment-service      | 8084 | payment_db  | mock / Razorpay test mode               |
| notification-service | 8085 | —           | consumes Kafka events, sends email/logs |

## Package layout (per service)
`com.scaler.ecom.<service>` →  `controller`, `service`, `repository`, `domain` (entities),
`dto`, `mapper`, `config`, `exception`, `event` (Kafka producers/consumers).
- Controllers are thin: validate → call service → return DTO. Never return entities.
- Use records for DTOs and events. Constructor injection only (no field `@Autowired`).
- Global `@RestControllerAdvice` returning RFC 7807 `ProblemDetail`.

## Kafka events
Topic naming: `<domain>.<event>` e.g. `user.registered`, `order.created`, `payment.completed`, `payment.failed`.
Event payloads are records in each service's `event` package; include `eventId`, `occurredAt`.
Consumers must be idempotent (store processed `eventId`).

## Rules for Claude
0. **Start every session by reading `docs/HANDOFF.md`; end it by updating it** (`/resume`, `/handoff`). Work also happens in a separate Claude (Cowork) chat that reads/writes the same file.
1. **Plan before code** for any new service or feature; get approval, then implement.
2. Build one service at a time; it must compile and its tests must pass before moving on.
3. Write tests alongside code (unit for services, Testcontainers IT for repositories/Kafka).
4. After finishing a feature, update:
   - `docs/services/<service>.md` (endpoints, schema, class diagram in Mermaid, key decisions)
   - `docs/ai-usage-log.md` (what Claude did vs what I reviewed/changed — required for report declaration)
   - `docs/progress.md` (tick the plan)
5. Significant design choice → new ADR in `docs/adr/NNN-title.md`.
6. Keep it simple: this is an 18-day project. Prefer working + tested over feature-rich.
7. Never commit secrets. Use env vars with defaults in `application.yml`; real values in `.env` (gitignored).
8. Commit after each working step with a conventional message (`feat(user): ...`).

## Commands
- Infra up: `docker compose up -d` / down: `docker compose down`
- Build all: `mvn -q clean verify`
- Run one service: `mvn -pl services/user-service spring-boot:run`
- Full stack in Docker: `docker compose --profile app up -d --build`, then `bash scripts/smoke-test.sh`
- AWS: `docs/deployment.md` (`infra/aws/provision.sh`, `deploy.sh`, `teardown.sh`)
