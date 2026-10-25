# Benchmark: Redis cache on product detail (report Chapter 6 — Feature Development)

**Feature:** `GET /api/v1/products/{id}` — product detail page, the most-read endpoint in an e-commerce site.
**Optimization:** cache-aside with Redis (`@Cacheable("products")`, JSON values, TTL 10 min, evict on update/delete).
**Hypothesis:** with the cache, p95 latency drops and throughput rises because repeat reads skip
Hikari → MySQL → Hibernate (entity + category join) and become one Redis GET.

## Setup (same machine, same data, same load for both runs)
1. `docker compose up -d` (MySQL, Redis, Kafka)
2. Install k6: `winget install k6` (or https://k6.io)
3. Build once: `mvn -pl services/product-service -am package -DskipTests`

## Run A — cache OFF (baseline)
```
set CACHE_TYPE=none
java -jar services/product-service/target/product-service-0.1.0-SNAPSHOT.jar
# other terminal:
k6 run -e LABEL=no-cache benchmarks/product-cache/product-detail.js
```

## Run B — cache ON
```
set CACHE_TYPE=redis
docker exec ecom-redis redis-cli FLUSHALL
java -jar services/product-service/target/product-service-0.1.0-SNAPSHOT.jar
k6 run -e LABEL=redis benchmarks/product-cache/product-detail.js
```
(PowerShell: use `$env:CACHE_TYPE="none"` instead of `set`.)

Optional: repeat each run 3× and report the median; also try `-e VUS=100`.

## Evidence to capture for the report
- The two summary lines printed by k6 → `RESULTS.md` table
- `results-no-cache.json`, `results-redis.json` (raw data)
- Screenshot: `docker exec -it ecom-redis redis-cli KEYS "product-service:*"` and `GET "product-service:products::42"`
- Optional: `curl localhost:8082/actuator/metrics/http.server.requests` before/after

## Load profile
50 virtual users, 10 s warm-up (excluded) + 60 s measured, 500-id hot set with 80/20 skew.
