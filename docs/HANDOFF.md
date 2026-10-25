# HANDOFF — shared state between Claude sessions (Cowork chat ⇄ Claude Code)

Every session: READ this first, UPDATE it last. Newest entry on top. Keep it short.

## Current state (2026-10-29)
- All 6 services green (185 tests) & pushed. Benchmark done (p95 13.6×).
- (Correction to earlier note: notification uses plain string templates + an in-memory eventId set, not Mustache/table;
  payment mock declines amounts > ₹100,000.)
- **Day 7 written, NOT yet run:**
  - `Dockerfile` (one multi-stage file, `--build-arg SERVICE=…`, non-root JRE 21), `.dockerignore`, `.gitattributes`
  - `docker-compose.yml`: infra by default + 6 services under profile `app` (only gateway publishes 8080);
    Kafka healthcheck added; `docker-compose.aws.yml` overlay (no local MySQL, Redis/Kafka unpublished).
  - `infra/aws/`: provision.sh (SGs + RDS + EC2 via AWS CLI), ec2-user-data.sh, init-rds.sh, deploy.sh, teardown.sh
  - `scripts/smoke-test.sh` (curl + jq, through gateway, waits for PAID)
  - `docs/deployment.md` (AWS diagram, SG table, cost, steps, screenshot checklist)
- Watch-outs: compose `!reset`/`!override` need Compose ≥ 2.24.4; Dockerfile glob `${SERVICE}-*-SNAPSHOT.jar`;
  services may restart a few times on first boot until Kafka/MySQL are ready (restart: unless-stopped).

## Next
1. Local: `docker compose down` (stop infra-only stack) → `docker compose --profile app up -d --build` →
   `bash scripts/smoke-test.sh` (Git Bash/WSL; needs jq) → fix anything → commit + push.
2. AWS: `provision.sh` → SSH → clone → `.env` → `deploy.sh` → smoke test from laptop → screenshots (checklist in
   docs/deployment.md) → `teardown.sh`. Save screenshots under `report/screenshots/`.
3. Days 8–9 (Oct 30–31): report chapters from docs/ (use `/report-chapter`).

## Log
- 2026-10-29 · Cowork: wrote Day 7 Docker + AWS scripts + smoke test + deployment guide.
- 2026-10-28 · Claude Code: all 6 modules 185/185 green; pushed.
- 2026-10-28 · Cowork: wrote Day 6 payment, notification, gateway.
- 2026-10-27 · Claude Code / Cowork: Day 5 order-service (43/43).
- 2026-10-26 · Claude Code / Cowork: Day 4 product-service (70/70), k6 benchmark.
- 2026-10-25 · Claude Code / Cowork: Day 3 user-service (46/46); re-plan; Docker IT fix.
- 2026-10-14 · Cowork: Day 1 skeleton + Day 2 user-service.
