# Scoped PRD & HLD (18-day version)

Derived from the original PRD/HLD (e-commerce website). Items marked **[stretch]** are done only if time permits.

## Functional requirements
### 1. User management — user-service
- 1.1 Register with email + password (social login **[stretch]**)
- 1.2 Login → JWT access token (session = token expiry, logout = client discard / denylist in Redis)
- 1.3 View / update profile, manage addresses
- 1.4 Password reset via time-limited token (sent through notification-service)

### 2. Product catalog — product-service
- 2.1 Browse categories, list products by category (paginated)
- 2.2 Product detail page
- 2.3 Keyword search (MySQL FULLTEXT; Elasticsearch **[stretch]**)
- Redis cache on product detail / category listing (**benchmark feature for Chapter 6**)

### 3. Cart & checkout — order-service
- 3.1 Add / update / remove cart items (cart stored in Redis)
- 3.2 Review cart: items, quantities, totals
- 3.3 Checkout: address + payment method → creates order (PENDING)

### 4. Order management — order-service
- 4.1 Order confirmation (event → email)
- 4.2 Order history
- 4.3 Order status tracking (PENDING → PAID → SHIPPED → DELIVERED / CANCELLED)

### 5. Payment — payment-service
- 5.1 Payment methods (mock provider; Razorpay/Stripe test mode **[stretch]**)
- 5.2 Idempotent payment processing, transaction log
- 5.3 Payment receipt (event → email)

### 6. Notifications — notification-service
- Consumes `user.registered`, `user.password-reset-requested`, `order.created`, `payment.completed`, `payment.failed`
- Sends email via SMTP (Mailpit/Gmail) or logs; Amazon SES **[stretch]**

## Non-functional
- Stateless services, JWT auth validated at gateway
- p95 latency on product reads improved by caching (measured)
- Database-per-service, async integration via Kafka, idempotent consumers
- Deployed on AWS (EC2 + RDS MySQL + Redis), Dockerised

## HLD (scoped)
```
Client → [ALB] → api-gateway (Spring Cloud Gateway, JWT)
          ├─ user-service ── MySQL user_db ──┐
          ├─ product-service ─ MySQL product_db + Redis cache
          ├─ order-service ─ MySQL order_db + Redis cart
          ├─ payment-service ─ MySQL payment_db
          └─ notification-service (consumer only)
                         ↕ Kafka topics
```
Checkout flow (choreography saga):
`order.created` → payment-service processes → `payment.completed | payment.failed`
→ order-service updates status → notification-service emails user.

## Deviations from original HLD (justify in report)
| Original | Scoped | Reason |
|---|---|---|
| Kong gateway | Spring Cloud Gateway | Same Java stack, less ops overhead |
| Cart in MongoDB + Redis | Redis only | Cart is ephemeral key-value data; one less datastore |
| Elasticsearch search | MySQL FULLTEXT first | Time; ES as stretch |
| Amazon SES | SMTP / log first | Time; SES sandbox as stretch |
