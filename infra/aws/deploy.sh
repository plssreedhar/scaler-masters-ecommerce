#!/usr/bin/env bash
# Build and (re)start the whole stack on the EC2 host, then smoke-test it. Run from the repo root.
set -euo pipefail
[ -f .env ] || { echo "Create .env first (cp .env.example .env and fill the AWS section)"; exit 1; }
COMPOSE="docker compose -f docker-compose.yml -f docker-compose.aws.yml --profile app"

bash infra/aws/init-rds.sh
git pull --ff-only || true
DOCKER_BUILDKIT=1 $COMPOSE build
$COMPOSE up -d
echo "Waiting for the gateway…"
for i in $(seq 1 60); do
  curl -fsS http://localhost:8080/actuator/health >/dev/null 2>&1 && break
  sleep 5
done
$COMPOSE ps
bash scripts/smoke-test.sh http://localhost:8080
