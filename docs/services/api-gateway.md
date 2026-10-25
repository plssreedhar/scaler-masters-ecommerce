# api-gateway

Port **8080** — the only port clients use. Spring Cloud Gateway (reactive, Netty).

| Path prefix | Routed to |
|---|---|
| `/api/v1/auth/**`, `/api/v1/users/**` | user-service :8081 |
| `/api/v1/products/**`, `/api/v1/categories/**` | product-service :8082 |
| `/api/v1/cart/**`, `/api/v1/orders/**` | order-service :8083 |
| `/api/v1/payments/**` | payment-service :8084 |

Cross-cutting: `X-Request-Id` correlation id (generated or propagated, echoed back, logged with status + latency),
CORS for the frontend origin, per-route response timeout (10 s). `GET /actuator/gateway/routes` lists routes.

Design choice: **JWT is verified in each service, not only at the edge** (defence in depth; services stay safe even if
reached directly inside the VPC). Improvements: edge rate limiting (Redis `RequestRateLimiter`), circuit breaker with
fallback, JWT pre-validation at the edge.

Test: `ApiGatewayRoutingTest` starts four fake backends and asserts every prefix lands on the right one, headers are
forwarded, unknown paths 404 (no Docker needed).
