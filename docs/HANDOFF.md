# HANDOFF — shared state between Claude sessions (Cowork chat ⇄ Claude Code)

Every session: READ this first, UPDATE it last. Newest entry on top. Keep it short.

## Current state (2026-10-26, evening)
- Done & green: Days 1–3 user-service (46/46), Day 4 product-service (70/70); **benchmark complete**.
- Benchmark results (50 VUs, 60s, 80/20 hot set, same machine):
  - no-cache: p95=189 ms, 473 req/s
  - Redis cache: p95=14 ms, 5002 req/s → **13.6× p95 improvement, 10.6× throughput**
  - Full numbers + analysis in `benchmarks/product-cache/RESULTS.md`
- Machine-local: `~/.testcontainers.properties` (Docker npipe host) — not in git; recreate on new machine.
- Schedule: today is Oct 26, deadline Nov 1 — 5 days left, Days 5–9 still to do.

## Next
1. Day 5 (Oct 27): order-service — Redis cart (`HSET ecom:cart:{userId}` per item), checkout
   (call product-service `/batch` for prices, user-service `/me` ignored — use JWT claim),
   order history/status, Kafka `order.created` event.

## Log
- 2026-10-26 · Claude Code: k6 benchmark run; RESULTS.md filled; all docs + pushed.
- 2026-10-26 · Claude Code: product-service build + fix `/error` permitAll; 70/70 green; pushed.
- 2026-10-26 · Cowork: wrote Day 4 product-service + tests + k6 kit + docs; admin seed in user-service.
- 2026-10-25 · Claude Code: Day 3 build green first run, 46/46.
- 2026-10-25 · Cowork: re-planned to 7 days; wrote Day 3 user-service features + tests + docs.
- 2026-10-25 · Claude Code: fixed IT Docker issue (`~/.testcontainers.properties` + Testcontainers 1.21.4).
- 2026-10-14 · Cowork: Day 1 skeleton + Day 2 user-service written and committed.
