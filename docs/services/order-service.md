# order-service

Port **8083** · DB **order_db** · Cart in **Redis** · Produces **order.created**, **order.cancelled** ·
Consumes **payment.completed**, **payment.failed** · Calls product-service (`/products/batch`) and user-service (`/users/me/addresses/{id}`)

## Endpoints (all require a JWT)
| Method | Path | Notes |
|---|---|---|
| GET | `/api/v1/cart` | cart priced **live** (one batch call); flags removed / out-of-stock lines; `checkoutReady` |
| PUT | `/api/v1/cart/items/{productId}` | `{quantity}` 1–10; max 50 distinct products; 400 unknown product |
| DELETE | `/api/v1/cart/items/{productId}` | remove line |
| DELETE | `/api/v1/cart` | empty cart (204) |
| POST | `/api/v1/orders` | checkout `{addressId, paymentMethod: CARD/UPI/NET_BANKING/COD}`, optional `Idempotency-Key` header → 201 (new) / 200 + `Idempotent-Replayed: true` (retry); 400 empty cart; 404 address; **409 with `problems[]`** if stock/availability changed; 503 if a dependency is down |
| GET | `/api/v1/orders?page=&size=` | my orders, newest first (summary) |
| GET | `/api/v1/orders/{id}` | detail + **tracking** (status history). Other users' orders → 404; ADMIN sees all |
| POST | `/api/v1/orders/{id}/cancel` | optional `{reason}`; allowed in PENDING_PAYMENT / PAID / PAYMENT_FAILED |
| PATCH | `/api/v1/orders/{id}/status` | **ADMIN**: `SHIPPED` or `DELIVERED` only |

## Order state machine
```mermaid
stateDiagram-v2
    [*] --> PENDING_PAYMENT : checkout
    PENDING_PAYMENT --> PAID : payment.completed
    PENDING_PAYMENT --> PAYMENT_FAILED : payment.failed
    PENDING_PAYMENT --> CANCELLED : cancel
    PAID --> SHIPPED : admin
    PAID --> CANCELLED : cancel (refund due)
    PAYMENT_FAILED --> CANCELLED : cancel
    SHIPPED --> DELIVERED : admin
    DELIVERED --> [*]
    CANCELLED --> [*]
```
Every transition is recorded in `order_status_history` (from, to, reason, time) and returned as `tracking`.

## Checkout sequence (choreography saga, step 1)
```mermaid
sequenceDiagram
    participant C as Client
    participant O as order-service
    participant R as Redis (cart)
    participant P as product-service
    participant U as user-service
    participant DB as MySQL order_db
    participant K as Kafka
    C->>O: POST /orders {addressId, UPI} + Idempotency-Key
    O->>DB: key seen before? → return original (200)
    O->>R: HGETALL ecom:cart:{userId}
    O->>P: GET /products/batch?ids=…   (live price + stock)
    O->>U: GET /users/me/addresses/{id} (caller's JWT forwarded)
    Note over O: all remote calls BEFORE the DB transaction
    O->>DB: BEGIN; INSERT order + items + history; COMMIT
    O-->>K: order.created (after commit)
    O-->>R: DEL cart (after commit)
    O->>C: 201 PENDING_PAYMENT
    K-->>O: payment.completed / payment.failed (from payment-service)
    O->>DB: PENDING_PAYMENT → PAID / PAYMENT_FAILED (idempotent)
```

## Class diagram
```mermaid
classDiagram
    class Order {
      Long id; Long userId; OrderStatus status; BigDecimal totalAmount; String currency
      PaymentMethod paymentMethod; String idempotencyKey; String paymentReference; long version
      +place(...)$ Order
      +addItem(...)
      +transitionTo(next, reason, now)
    }
    class OrderItem { Long productId; String sku; String productName; BigDecimal unitPrice; int quantity; BigDecimal lineTotal }
    class OrderStatusChange { OrderStatus from; OrderStatus to; String reason; LocalDateTime changedAt }
    class ShippingAddress { <<embeddable>> recipient, phone, line1, line2, city, state, postalCode, country }
    class OrderStatus { <<enum>> +canTransitionTo(next) }
    Order "1" *-- "*" OrderItem
    Order "1" *-- "*" OrderStatusChange
    Order *-- ShippingAddress
    Order --> OrderStatus
    class CartStore { <<interface>> get, setQuantity, remove, clear }
    RedisCartStore ..|> CartStore
    CartService --> CartStore
    CartService --> ProductClient
    OrderService --> OrderRepository
    OrderService --> CartStore
    OrderService --> ProductClient
    OrderService --> UserClient
    PaymentEventsListener --> OrderService
    OrderEventPublisher ..> Kafka
```

## ER diagram
```mermaid
erDiagram
    ORDERS ||--|{ ORDER_ITEMS : contains
    ORDERS ||--|{ ORDER_STATUS_HISTORY : tracks
    ORDERS {
      BIGINT id PK
      BIGINT user_id "logical ref to user-service"
      VARCHAR status
      DECIMAL total_amount
      CHAR currency
      VARCHAR payment_method
      VARCHAR idempotency_key "UK (user_id, idempotency_key)"
      VARCHAR ship_recipient "…ship_* address snapshot"
      VARCHAR payment_reference
      DATETIME created_at
      DATETIME updated_at
      BIGINT version
    }
    ORDER_ITEMS {
      BIGINT id PK
      BIGINT order_id FK
      BIGINT product_id "logical ref to product-service"
      VARCHAR sku
      VARCHAR product_name
      DECIMAL unit_price
      INT quantity
      DECIMAL line_total
    }
    ORDER_STATUS_HISTORY {
      BIGINT id PK
      BIGINT order_id FK
      VARCHAR from_status
      VARCHAR to_status
      VARCHAR reason
      DATETIME changed_at
    }
```
`user_id` / `product_id` are **logical** references — no cross-database FKs (database-per-service).

## Key decisions
- **Cart in Redis hash** (`ecom:cart:{userId}`: productId → qty), 30-day sliding TTL. Cart is ephemeral, write-heavy
  key-value data — a relational table adds nothing. Prices are never stored in the cart; always read live.
- **Snapshots at checkout:** product name/SKU/unit price and the shipping address are copied into the order, so later
  catalog/address edits don't rewrite history.
- **Remote calls outside the DB transaction** (`TransactionTemplate` only around the insert) — no DB connection held while
  waiting on the network; timeouts 2 s connect / 3 s read; dependency failure → 503 (not a hung request).
- **Idempotent checkout** via `Idempotency-Key` + unique `(user_id, idempotency_key)` index; concurrent duplicates are
  resolved by the index.
- **Choreography saga** over Kafka (no central orchestrator): order.created → payment-service → payment.completed/failed.
  Consumers are idempotent through the state machine; malformed events are logged and skipped.
- **Ownership check via user-service:** the caller's JWT is forwarded when reading the address, so a user can't ship to
  another user's address id.
- **Status changes are domain methods** (`Order.transitionTo`) guarded by an explicit state machine + optimistic locking.
- `@BatchSize(50)` on items: order-history page = 2 queries instead of N+1.

## Known limitations / improvements (for report)
- **Stock is checked, not reserved** at checkout → two buyers can race for the last unit. Fix: product-service consumes
  `order.created`, decrements with `UPDATE … SET stock = stock - ? WHERE id = ? AND stock >= ?`, emits `stock.reserved/failed`.
- Same dual-write caveat as other services (after-commit publish) → Transactional Outbox.
- No circuit breaker/retry on product/user calls → Resilience4j.
- Refund on cancelling a PAID order is signalled (`order.cancelled` with previousStatus=PAID) but handled by payment-service (Day 6).

## Tests
| Test | Type | Docker |
|---|---|---|
| `OrderTest` | domain: totals, history, state-machine matrix (12 cases) | no |
| `CartServiceTest` | live pricing, out-of-stock/removed flags, limits, add/remove (in-memory cart store) | no |
| `OrderServiceTest` | empty cart, stock conflict, snapshots + event, idempotent replay, ownership, cancel rules, admin transitions, payment events idempotent | no |
| `OrderControllerTest` | `@WebMvcTest` + security: 401, 201/200 replay header, 409 problems, validation, ADMIN-only PATCH | no |
| `OrderServiceApplicationIT` | MySQL + Redis + Kafka: cart → checkout → replay → cart cleared → order.created → payment.completed → PAID → 404 for other user → admin SHIPPED | yes |
