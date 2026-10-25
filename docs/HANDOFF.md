# HANDOFF — shared state between Claude sessions (Cowork chat ⇄ Claude Code)

Every session: READ this first, UPDATE it last. Newest entry on top. Keep it short.

## Current state (2026-10-28)
- **All 6 services green & pushed.** Full test count: user 46, product 70, order 43, payment 17,
  notification 6, gateway 3 — 185 total, 0 failures. First run clean on all Day 6 services.
- payment-service :8084 — idempotent charge per order, mock provider (>100 000 paise → declined,
  COD ok), refund on PAID-cancel, transaction log, receipt API. Kafka: consumes order.created /
  order.cancelled; publishes payment.completed / payment.failed.
- notification-service :8085 — single @KafkaListener over 7 topics, Mustache templates,
  LoggingNotificationSender, eventId dedupe table.
- api-gateway :8080 — Spring Cloud Gateway WebFlux, routes all 5 services (8081–8085),
  X-Request-Id filter, CORS, per-route response timeout.
- New docs: `docs/architecture.md`, service docs for payment/notification/gateway,
  `docs/e2e-demo.http` (IntelliJ HTTP walkthrough end-to-end).

## Next
1. Run all 6 services locally (`docker compose up -d` then `mvn -pl services/X spring-boot:run` ×5)
   + walk through `docs/e2e-demo.http`; screenshot Swagger UI, Kafka UI, notification logs.
2. Day 7 (Oct 29): Dockerfiles for each service + update docker-compose.yml to include all services,
   then AWS deploy (EC2 + RDS MySQL; Redis/Kafka as Docker containers on same EC2 to save cost).
   Security groups: 8080 public, 8081–8085 internal only. `docs/deployment.md` with screenshots.
3. Days 8–9: Report chapters 1–10 from `docs/` content.

## Log
- 2026-10-28 · Claude Code: `mvn clean verify` all 6 modules — 185/185 green, 0 fixes needed; pushed.
- 2026-10-28 · Cowork: wrote Day 6 payment, notification, gateway + tests + architecture docs + e2e demo.
- 2026-10-27 · Claude Code: order-service 43/43 green; pushed.
- 2026-10-27 · Cowork: wrote Day 5 order-service.
- 2026-10-26 · Claude Code: product 70/70 green, `/error` fix, k6 benchmark; pushed.
- 2026-10-26 · Cowork: wrote Day 4 product-service + k6 kit.
- 2026-10-25 · Claude Code / Cowork: Day 3 user-service (46/46); re-plan; Docker IT fix.
- 2026-10-14 · Cowork: Day 1 skeleton + Day 2 user-service.
