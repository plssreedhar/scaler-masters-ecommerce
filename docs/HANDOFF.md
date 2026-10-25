# HANDOFF — shared state between Claude sessions (Cowork chat ⇄ Claude Code)

Every session: READ this first, UPDATE it last. Newest entry on top. Keep it short.

## Current state (2026-10-25)
- Done: repo skeleton (Day 1), user-service register/login/me (Day 2).
- Last local build (2026-10-25 13:27): **BUILD SUCCESS — 20 unit + 3 IT tests pass (23/23)**.
- IT fix: Docker Desktop on Windows uses `npipe:////./pipe/dockerDesktopLinuxEngine`; `~/.testcontainers.properties` created with that host. **This file is machine-local and not in git** — recreate on a new machine.
- Schedule: today is Oct 25, deadline Nov 1 — 7 days left, Days 3–18 still to do. Re-scope is critical.

## Next
1. Re-plan remaining days in docs/progress.md to fit in 7 days (priority: product-service, order-service, payment-service, api-gateway; cut notification-service to Kafka log-only; collapse days).
2. Start Day 3: user-service profile + addresses + password-reset endpoints.

## Log
- 2026-10-25 · Claude Code: fixed IT Docker issue (`~/.testcontainers.properties` + Testcontainers 1.21.3→1.21.4); all 23 tests pass.
- 2026-10-25 · Cowork: diagnosed IT failures from target/failsafe-reports; created this file + /resume, /handoff commands.
- 2026-10-14 · Cowork: Day 1 skeleton + Day 2 user-service written and committed.
