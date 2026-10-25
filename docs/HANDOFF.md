# HANDOFF — shared state between Claude sessions (Cowork chat ⇄ Claude Code)

Every session: READ this first, UPDATE it last. Newest entry on top. Keep it short.

## Current state (2026-10-26)
- Done & green: Day 1 skeleton, Days 2–3 user-service (46/46).
- **Day 4 product-service written, NOT yet built** (static review only):
  categories, products, paginated browse, FULLTEXT search, batch-by-ids, Redis cache on `GET /products/{id}`,
  ADMIN-only writes (JWT verified with user-service's secret), soft delete. Root pom now includes the module.
- user-service gained `V3__seed_admin.sql` → `admin@ecom.local` / `Admin@12345` (dev only). Re-run user-service tests too.
- Benchmark kit ready: `benchmarks/product-cache/` (k6 script, README steps, RESULTS.md table to fill).
- Watch-outs if red: native `Page<Long> searchIds` (count query / LIMIT), `INSERT … WITH RECURSIVE` seed on MySQL 8.4,
  Redis `@ServiceConnection(name = "redis")` on GenericContainer, Jackson2JsonRedisSerializer for records.
- GitHub remote: origin = plssreedhar/scaler-masters-ecommerce (private).

## Next
1. `mvn -pl services/user-service,services/product-service verify` → fix red → commit + push.
2. Run the benchmark (README) → fill `benchmarks/product-cache/RESULTS.md` → commit.
3. Day 5 (Oct 27): order-service — Redis cart, checkout (address from user-service, prices from product-service batch), orders.

## Log
- 2026-10-26 · Cowork: wrote Day 4 product-service + tests + k6 kit + docs; admin seed in user-service.
- 2026-10-25 · Claude Code: Day 3 build green first run, 46/46; set up GitHub remote.
- 2026-10-25 · Cowork: re-planned to 7 days; wrote Day 3 user-service features + tests + docs.
- 2026-10-25 · Claude Code: fixed IT Docker issue (`~/.testcontainers.properties` + Testcontainers 1.21.4).
- 2026-10-14 · Cowork: Day 1 skeleton + Day 2 user-service written and committed.
