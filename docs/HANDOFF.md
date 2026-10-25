# HANDOFF — shared state between Claude sessions (Cowork chat ⇄ Claude Code)

Every session: READ this first, UPDATE it last. Newest entry on top. Keep it short.

## Current state (2026-10-26)
- Done & green: Days 1–3 user-service (46/46), Day 4 product-service (70/70 total).
- Last build (2026-10-26 17:07): **BUILD SUCCESS — 70/70 tests (66 unit + 4 IT); pushed to origin**.
- Fix applied: `SecurityConfig` in product-service was missing `.requestMatchers("/error").permitAll()` —
  Spring Boot's internal `/error` dispatch re-entered the Security chain anonymously, overriding the 403
  with a 401. Adding that rule fixed `writesNeedAdmin` IT assertion.
- Benchmark kit ready in `benchmarks/product-cache/` — not yet run. Run it and fill RESULTS.md.
- Machine-local: `~/.testcontainers.properties` (Docker npipe host) — not in git; recreate on new machine.
- Schedule: today is Oct 26, deadline Nov 1 — 5 days left, Days 5–9 still to do.

## Next
1. Run the k6 benchmark (see `benchmarks/product-cache/README.md`) → fill `RESULTS.md` → commit.
2. Day 5 (Oct 27): order-service — Redis cart, checkout (prices from product-service `/batch`), orders, history.

## Log
- 2026-10-26 · Claude Code: product-service build + fix `/error` permitAll; 70/70 green; pushed.
- 2026-10-26 · Cowork: wrote Day 4 product-service + tests + k6 kit + docs; admin seed in user-service.
- 2026-10-25 · Claude Code: Day 3 build green first run, 46/46.
- 2026-10-25 · Cowork: re-planned to 7 days; wrote Day 3 user-service features + tests + docs.
- 2026-10-25 · Claude Code: fixed IT Docker issue (`~/.testcontainers.properties` + Testcontainers 1.21.4).
- 2026-10-14 · Cowork: Day 1 skeleton + Day 2 user-service written and committed.
