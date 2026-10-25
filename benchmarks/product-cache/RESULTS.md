# Results — product detail, cache off vs on

Machine: AMD64 / Windows 11 · Date: 2026-10-26 · Load: 50 VUs, 60 s, 500-id hot set (80/20 skew)
Tool: k6 v2.3.0 · Service: product-service 0.1.0-SNAPSHOT · MySQL 8.4 · Redis 7.4

| label    | avg ms | p50 ms | p95 ms | p99 ms | req/s  |
|----------|--------|--------|--------|--------|--------|
| no-cache | 96.09  | 80.75  | 189.32 | 283.77 | 473.4  |
| redis    | 8.41   | 7.64   | 13.93  | 23.92  | 5002.2 |

**Improvement: p95 13.6× lower (189 ms → 14 ms), throughput 10.6× higher (473 → 5002 req/s)**

Notes / observations:
- Cache-aside pattern: `@Cacheable("products")` on `ProductService.getById()`, TTL 10 min.
- 80/20 skew (80% of traffic hits the hottest 100 ids) means cache hit rate is very high once warm.
- Cache eviction on `PUT /products/{id}` and `DELETE /products/{id}` (`@CacheEvict`) keeps data consistent.
- No-cache run is bottlenecked by MySQL: each request does a `SELECT p, c FROM products p JOIN categories c ON p.category_id = c.id WHERE p.id = ?` plus Hibernate entity materialisation. Connection pool (Hikari, 10 connections) saturates under 50 VUs.
- Redis run is CPU-bound: JSON deserialisation via `Jackson2JsonRedisSerializer`. Could be further improved with binary serialisation, but JSON is readable and sufficient.
- Raw k6 output saved to `results-no-cache.json` and `results-redis.json`.
