# E-commerce Microservices Platform — Scaler Masters Project

Spring Boot microservices (user, product, order, payment, notification) with MySQL, Redis, Kafka, deployed on AWS.

## Quick start
```bash
cp .env.example .env
docker compose up -d          # MySQL :3306, Redis :6379, Kafka :9092, Kafka UI :8090
mvn clean verify
```

## Layout
- `services/` — one Maven module per microservice
- `infra/` — local infra config
- `docs/` — scoped PRD, ADRs, per-service docs, progress, AI usage log
- `report/` — report outline, chapter drafts, diagrams
- `benchmarks/` — k6/JMeter scripts and results
- `.claude/commands/` — Claude Code slash commands: `/new-service`, `/report-chapter`, `/log-ai`
