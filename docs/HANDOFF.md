# HANDOFF — shared state between Claude sessions (Cowork chat ⇄ Claude Code)

Every session: READ this first, UPDATE it last. Newest entry on top. Keep it short.

## Current state (2026-10-28)
- Green & pushed: user (46), product (70), order (43). Benchmark done (p95 13.6×).
- **Day 6 written, NOT yet built** (static review only). All 6 modules now in root pom:
  - payment-service :8084 — consumes order.created/cancelled; mock provider (decline > 100000, COD ok);
    one payment per order (unique order_id), redelivery re-publishes result; refunds; transaction log; receipt API.
  - notification-service :8085 — one listener over 7 topics, templates, LoggingNotificationSender, eventId dedupe.
  - api-gateway :8080 — Spring Cloud Gateway routes, X-Request-Id, CORS, response timeout.
- New docs: `docs/architecture.md` (HLD + saga diagrams, topic table), service docs, `docs/e2e-demo.http`
  (IntelliJ HTTP client walkthrough through the gateway).
- Watch-outs if red:
  - api-gateway artifact `spring-cloud-starter-gateway-server-webflux` (Spring Cloud 2025.0 name). If unresolved,
    try `spring-cloud-starter-gateway`. `RouteMetadataUtils.RESPONSE_TIMEOUT_ATTR` metadata.
  - notification `@KafkaListener(topics = "#{'${app.notification.topics}'.split(',')}")` SpEL.
  - payment IT timings (consumer polls up to 30 s).

## Next
1. `mvn verify` (all modules) → fix red → commit + push.
2. Run all 6 services locally + `docs/e2e-demo.http` end-to-end; screenshot Swagger/Kafka UI/notification log for the report.
3. Day 7 (Oct 29): Dockerfiles + docker-compose for all services, then AWS (EC2 + RDS MySQL; Redis/Kafka as
   containers on EC2 to save cost), security groups, screenshots → `docs/deployment.md`.

## Log
- 2026-10-28 · Claude Code: completed order-service session (docs, commit, push); no Day 6 build this session.
- 2026-10-28 · Cowork: wrote Day 6 payment, notification, gateway + tests + architecture docs + e2e demo.
- 2026-10-27 · Claude Code: order-service 43/43 green; pushed.
- 2026-10-27 · Cowork: wrote Day 5 order-service.
- 2026-10-26 · Claude Code: product 70/70 green, `/error` fix, k6 benchmark; pushed.
- 2026-10-26 · Cowork: wrote Day 4 product-service + k6 kit.
- 2026-10-25 · Claude Code / Cowork: Day 3 user-service (46/46); re-plan; Docker IT fix.
- 2026-10-14 · Cowork: Day 1 skeleton + Day 2 user-service.
