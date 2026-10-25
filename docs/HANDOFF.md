# HANDOFF — shared state between Claude sessions (Cowork chat ⇄ Claude Code)

Every session: READ this first, UPDATE it last. Newest entry on top. Keep it short.

## Current state (2026-10-27)
- Green: user-service (46), product-service (70), order-service (43) — all pushed.
- order-service: 41 unit + 2 IT, first-run green. Cart (Redis hash), live-priced cart view,
  idempotent checkout (Idempotency-Key), address + price snapshots, order state machine +
  tracking history, cancel, ADMIN ship/deliver, Kafka `order.created`/`order.cancelled`,
  consumers for `payment.completed`/`payment.failed`.
- Contract for Day 6 payment-service (must match `PaymentResultEvent`):
  publish to `payment.completed` / `payment.failed`, key=orderId, JSON
  `{eventId, occurredAt, orderId, paymentId, status, amount, reason}`; consume `order.created`
  (`{eventId, occurredAt, orderId, userId, totalAmount, currency, paymentMethod, items[]}`) and `order.cancelled`
  (`previousStatus=PAID` → refund).
- Watch-out for all new services: add `.requestMatchers("/error").permitAll()` to SecurityConfig
  (Spring Boot `/error` dispatch re-enters the filter chain anonymously; omitting this causes
  403 → 401 override — same root cause that hit product-service).
- Known gap (documented): stock checked but not reserved at checkout.

## Next
1. Day 6 (Oct 28): payment-service (mock provider, idempotent per orderId, refund on PAID cancel) +
   notification log-only consumer (or fold into payment/user) + api-gateway (Spring Cloud Gateway, routes 8081–8084).
   Uncomment `payment-service` module in root `pom.xml` when ready.
2. Apply `/error` permitAll fix to order-service SecurityConfig (same as product-service) — do this
   before or during Day 6 to prevent the same 401 override issue.
3. Optional if time: product-service stock decrement on `payment.completed`.

## Log
- 2026-10-27 · Claude Code: order-service `mvn verify` 43/43 green first run; committed + pushed.
- 2026-10-27 · Cowork: wrote Day 5 order-service + tests + docs.
- 2026-10-26 · Claude Code: k6 benchmark run; RESULTS.md filled; pushed.
- 2026-10-26 · Claude Code: product-service build + fix `/error` permitAll; 70/70 green; pushed.
- 2026-10-26 · Cowork: wrote Day 4 product-service + tests + k6 kit + docs; admin seed in user-service.
- 2026-10-25 · Claude Code: Day 3 build green, 46/46.
- 2026-10-25 · Cowork: re-planned to 7 days; wrote Day 3 user-service.
- 2026-10-14 · Cowork: Day 1 skeleton + Day 2 user-service.
