# Progress (deadline 2026-11-01)

Re-planned on 2026-10-25: 7 days left. Original 18-day plan compressed; scope cuts marked ✂.

| Day | Date | Goal | Done |
|---|---|---|---|
| 1 | Oct 14 | Repo skeleton, CLAUDE.md, docker-compose, docs, report outline | [x] |
| 2 | Oct 14–25 | user-service: register/login/JWT/me (23/23 tests green) | [x] |
| 3 | Oct 25 | user-service: profile, change password, addresses, password reset | [x] 46/46 tests green (42 unit + 4 IT) |
| 4 | Oct 26 | product-service: categories, products, search + Redis cache + before/after benchmark | [x] 28 product-service tests green (70 incl. user-service at the time); benchmark: p95 189→14 ms (13.6×), 473→5002 req/s (10.6×) |
| 5 | Oct 27 | order-service: Redis cart, checkout, order history/status | [x] 43/43 tests green (41 unit + 2 IT) |
| 6 | Oct 28 | payment-service (mock) + Kafka saga; notification = log-only consumer ✂; api-gateway | [x] all 6 modules green (user 46, product 70, order 43, payment 17, notification 6, gateway 3) |
| 7 | Oct 29 | Dockerfiles, AWS deploy (EC2 + RDS + Redis/Kafka containers), screenshots, k6 numbers | [x] Deployed to AWS 2026-12-25 (EC2 + RDS), smoke test passed over the internet, screenshots taken, torn down |
| 8 | Nov 24 | Report ch. 1–5 | [x] drafted |
| 9 | Nov 24 | Report ch. 6–10, front matter, formatting, 40-page check | [x] drafted (74 pp); screenshots + names pending |
| — | Dec 25 | Report finalised (75 pp) + submit | [~] report built; submission by me |

✂ Cut / stretch: logout denylist (client discards token; short TTL), social login, Elasticsearch, SES email, real payment gateway.
