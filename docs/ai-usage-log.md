# AI Usage Log

Required for the report's declaration of original work (disclosure of AI tool use).
Tools: Claude (Cowork) for planning/scaffolding; Claude Code for implementation.

| Date | Area | What AI did | What I reviewed / changed | Commands / prompts |
|---|---|---|---|---|
| 2026-10-14 | Setup | Read PRD/HLD + report template; proposed scoped plan; generated repo skeleton, CLAUDE.md, docker-compose, docs, report outline | Reviewed scope cuts and plan | Cowork chat |
| 2026-10-14 | user-service (Day 2) | Generated module pom, Flyway V1, User entity, register/login/me endpoints, JWT service + filter, security config, ProblemDetail handler, after-commit Kafka publisher, 5 test classes, service doc with Mermaid diagrams | Reviewed code; confirmed logic correct | Cowork chat: "do day 2 as well" |
| 2026-10-25 | user-service (ITs) | Diagnosed Testcontainers "Could not find a valid Docker environment" on Windows — Docker Desktop context is `desktop-linux` using pipe `dockerDesktopLinuxEngine`; created `~/.testcontainers.properties` with correct pipe; bumped Testcontainers 1.21.3→1.21.4; all 3 ITs now pass | Verified BUILD SUCCESS output | Claude Code: /resume |
| 2026-10-25 | Infra fix | Claude Code: diagnosed Testcontainers/Docker Desktop on Windows, bumped Testcontainers to 1.21.4, created ~/.testcontainers.properties | Ran build, confirmed 23/23 green | Claude Code `/resume` |
| 2026-10-25 | user-service (Day 3) | Cowork: re-planned remaining 7 days; generated V2 migration, profile update, change password, address book, password reset (hashed single-use tokens + Kafka event), @StrongPassword, 4 new/extended test classes, docs with ER + sequence diagrams | No fixes needed — 46/46 tests passed first run | Cowork chat: "lets start with day3" + Claude Code `/resume` |
