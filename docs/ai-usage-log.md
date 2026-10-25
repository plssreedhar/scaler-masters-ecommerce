# AI Usage Log

Required for the report's declaration of original work (disclosure of AI tool use).
Tools: Claude (Cowork) for planning/scaffolding; Claude Code for implementation.

| Date | Area | What AI did | What I reviewed / changed | Commands / prompts |
|---|---|---|---|---|
| 2026-10-14 | Setup | Read PRD/HLD + report template; proposed scoped plan; generated repo skeleton, CLAUDE.md, docker-compose, docs, report outline | Reviewed scope cuts and plan | Cowork chat |
| 2026-10-14 | user-service (Day 2) | Generated module pom, Flyway V1, User entity, register/login/me endpoints, JWT service + filter, security config, ProblemDetail handler, after-commit Kafka publisher, 5 test classes, service doc with Mermaid diagrams | Reviewed code; confirmed logic correct | Cowork chat: "do day 2 as well" |
| 2026-10-25 | Infra fix | Diagnosed Testcontainers "Could not find a valid Docker environment" — Docker Desktop context `desktop-linux` uses `npipe:////./pipe/dockerDesktopLinuxEngine`; created `~/.testcontainers.properties`; bumped Testcontainers 1.21.3→1.21.4 | Ran build, confirmed 23/23 green | Claude Code `/resume` |
| 2026-10-25 | user-service (Day 3) | Cowork: re-planned remaining 7 days; generated V2 migration, profile update, change password, address book, password reset (hashed single-use tokens + Kafka event), @StrongPassword, 4 new/extended test classes, docs with ER + sequence diagrams | No fixes needed — 46/46 tests passed first run | Cowork chat: "lets start with day3" + Claude Code `/resume` |
| 2026-10-26 | product-service (Day 4) | Claude Code: diagnosed IT failure (`writesNeedAdmin` got 401 not 403) using TRACE logging — root cause: Spring Boot `/error` dispatch re-entering Security filter chain anonymously and overriding `AccessDeniedHandler`'s 403; added `.requestMatchers("/error").permitAll()` to SecurityConfig; 70/70 tests green | Reviewed fix, confirmed root cause analysis | Claude Code `/resume` |
| 2026-10-26 | product-service (Day 4) | Cowork: generated module, Flyway schema (FULLTEXT, CHECKs) + 10k-row CTE seed, catalog/search/batch APIs, Redis cache-aside with TTL + error handler, JWT verifier + ADMIN-only writes, admin seed in user-service V3, 4 test classes, k6 benchmark kit, docs | Reviewed; no changes needed | Cowork chat: "lets start day4" |
| 2026-10-26 | Benchmark | Claude Code: ran k6 v2.3.0 benchmark (50 VUs, 60 s, 80/20 hot set) — no-cache: p95=189 ms, 473 req/s; Redis cache: p95=14 ms, 5002 req/s (13.6× p95 improvement, 10.6× throughput); filled RESULTS.md | Reviewed numbers | Claude Code "run the benchmark and log it" |
| 2026-10-27 | order-service (Day 5) | Cowork: generated module, Flyway schema (orders, items, status history), Redis cart store, product/user REST clients with timeouts, idempotent checkout with snapshots, order state machine, Kafka publish + payment-event consumers, 5 test classes, docs with state/sequence/ER diagrams | _To do: review, run `mvn verify`, note fixes_ | Cowork chat: "day 5" |
