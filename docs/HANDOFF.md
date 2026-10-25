# HANDOFF — shared state between Claude sessions (Cowork chat ⇄ Claude Code)

Every session: READ this first, UPDATE it last. Newest entry on top. Keep it short.

## Current state (2026-10-25, evening)
- Done: Day 1 skeleton, Day 2 auth, Day 3 user-service **all green**.
  Profile update, change password, address book CRUD, password reset (Kafka event + confirm).
- Last build (2026-10-25 13:39): **BUILD SUCCESS — 46/46 tests (42 unit + 4 IT)**.
- Machine-local: `~/.testcontainers.properties` (Docker npipe host) — not in git; recreate on new machine.
- Schedule: today is Oct 25, deadline Nov 1 — 6 days left, Days 4–9 still to do.

## Next
1. Day 4 (Oct 26): product-service — categories, products, MySQL FULLTEXT search, Redis cache, before/after benchmark.

## Log
- 2026-10-25 · Claude Code: Day 3 build green first run, 46/46; updated progress + docs.
- 2026-10-25 · Cowork: re-planned to 7 days; wrote Day 3 user-service features + tests + docs.
- 2026-10-25 · Claude Code: fixed IT Docker issue (`~/.testcontainers.properties` + Testcontainers 1.21.3→1.21.4); all 23 tests pass.
- 2026-10-14 · Cowork: Day 1 skeleton + Day 2 user-service written and committed.
