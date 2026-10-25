# HANDOFF — shared state between Claude sessions (Cowork chat ⇄ Claude Code)

Every session: READ this first, UPDATE it last. Newest entry on top. Keep it short.

## Current state (2026-10-25)
- Done: repo skeleton (Day 1), user-service register/login/me (Day 2).
- Last local build (2026-10-25 13:10): **compiles; 20/20 unit + controller tests pass**.
- **Failing: 2 integration tests** (`UserRepositoryIT`, `UserServiceApplicationIT`) —
  `IllegalStateException: Could not find a valid Docker environment` (Testcontainers can't reach Docker).
  Not a code bug. Likely causes, in order:
  1. Docker Desktop not running when `mvn verify` ran.
  2. Docker Engine 29+ rejects the old API version that Testcontainers 1.21.3 uses →
     bump `<testcontainers.version>` in root pom.xml to 1.21.4 (or later), re-run.
  3. If running Maven inside WSL2: enable Docker Desktop → Settings → Resources → WSL integration for that distro.
- Schedule: behind plan (docs/progress.md assumed Day 12 by today). Re-scope needed — see Next.

## Next
1. Fix the Docker/Testcontainers issue above; get `mvn -pl services/user-service verify` green; commit.
2. Re-plan remaining days in docs/progress.md (deadline 2026-11-01).

## Log
- 2026-10-25 · Cowork: diagnosed IT failures from target/failsafe-reports; created this file + /resume, /handoff commands.
- 2026-10-14 · Cowork: Day 1 skeleton + Day 2 user-service written and committed.
