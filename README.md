# E-commerce Microservices Platform — Scaler Masters Project

Spring Boot microservices (user, product, order, payment, notification) with MySQL, Redis, Kafka, deployed on AWS.

## Quick start
```bash
cp .env.example .env
docker compose up -d                           # infra only: MySQL :3306, Redis :6379, Kafka :9092, Kafka UI :8090
mvn clean verify                               # 185 tests (ITs need Docker)
docker compose --profile app up -d --build     # + all 6 services; API on http://localhost:8080
bash scripts/smoke-test.sh                     # end-to-end check through the gateway
```
AWS deployment: see `docs/deployment.md`. Architecture: `docs/architecture.md`. Demo requests: `docs/e2e-demo.http`.

## Layout
- `services/` — one Maven module per microservice
- `infra/` — local infra config
- `docs/` — scoped PRD, ADRs, per-service docs, progress, AI usage log
- `report/` — report outline, chapter drafts, diagrams
- `benchmarks/` — k6/JMeter scripts and results
- `.claude/commands/` — Claude Code slash commands: `/new-service`, `/report-chapter`, `/log-ai`
