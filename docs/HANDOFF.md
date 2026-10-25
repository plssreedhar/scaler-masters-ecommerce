# HANDOFF — shared state between Claude sessions (Cowork chat ⇄ Claude Code)

Every session: READ this first, UPDATE it last. Newest entry on top. Keep it short.

## Current state (2026-10-25, evening)
- Done: Day 1 skeleton, Day 2 auth, **Day 3 user-service complete in code** (not yet built locally):
  profile update, change password, address book CRUD, password reset (request → Kafka event → confirm).
- New: Flyway `V2__addresses_and_password_reset.sql`, entities `Address`, `PasswordResetToken`,
  services `AddressService`, `PasswordResetService`, `@StrongPassword` constraint, `AddressController`.
- Tests added: `UserServiceTest`, `AddressServiceTest`, `PasswordResetServiceTest`, controller test extended (14 cases),
  `UserServiceApplicationIT` now has a 2nd e2e flow (address + reset via Kafka). Static review only — **run the build**.
- Watch-outs if the build fails:
  - `is_default BIT(1)` vs Hibernate boolean validation, `token_hash CHAR(64)` (entity has `columnDefinition`).
  - `AddressResponse.defaultAddress` JSON name.
- Plan re-compressed to 7 days — see docs/progress.md.
- Machine-local: `~/.testcontainers.properties` (Docker npipe host) — not in git.

## Next
1. `mvn -pl services/user-service verify` → fix anything red → commit.
2. Day 4 (Oct 26): product-service — categories, products, MySQL FULLTEXT search, Redis cache, before/after benchmark.

## Log
- 2026-10-25 · Cowork: re-planned to 7 days; wrote Day 3 user-service features + tests + docs.
- 2026-10-25 · Claude Code: fixed IT Docker issue (`~/.testcontainers.properties` + Testcontainers 1.21.3→1.21.4); all 23 tests pass.
- 2026-10-25 · Cowork: diagnosed IT failures from target/failsafe-reports; created this file + /resume, /handoff commands.
- 2026-10-14 · Cowork: Day 1 skeleton + Day 2 user-service written and committed.
