# Architecture (as built)

```mermaid
flowchart LR
    C[Client / Swagger / k6] --> GW[api-gateway :8080]
    GW --> U[user-service :8081]
    GW --> P[product-service :8082]
    GW --> O[order-service :8083]
    GW --> PAY[payment-service :8084]
    U --- UDB[(MySQL user_db)]
    P --- PDB[(MySQL product_db)]
    P --- R[(Redis)]
    O --- ODB[(MySQL order_db)]
    O --- R
    PAY --- PYDB[(MySQL payment_db)]
    O -- REST batch prices --> P
    O -- REST address (JWT fwd) --> U
    U -- user.registered / password-reset --> K{{Kafka}}
    O -- order.created / order.cancelled --> K
    K -- order.created / cancelled --> PAY
    PAY -- payment.completed / failed / refunded --> K
    K -- payment.* --> O
    K -- all customer events --> N[notification-service :8085]
```

## Checkout saga (choreography)
```mermaid
sequenceDiagram
    autonumber
    actor Cu as Customer
    participant GW as api-gateway
    participant O as order-service
    participant K as Kafka
    participant PAY as payment-service
    participant N as notification-service
    Cu->>GW: POST /api/v1/orders (JWT, Idempotency-Key)
    GW->>O: forward (+X-Request-Id)
    O->>O: validate cart vs catalog, snapshot, save PENDING_PAYMENT
    O-->>K: order.created
    O->>Cu: 201 PENDING_PAYMENT
    K-->>PAY: order.created
    PAY->>PAY: charge (mock provider), save payment
    PAY-->>K: payment.completed (or payment.failed)
    K-->>O: payment.completed
    O->>O: PENDING_PAYMENT → PAID (tracking +1)
    K-->>N: order.created, payment.completed
    N->>Cu: "Order received", "Order confirmed" emails
    Cu->>GW: GET /api/v1/orders/{id} → PAID
```
Compensation: cancelling a PAID order emits `order.cancelled(previousStatus=PAID)` → payment-service refunds →
`payment.refunded` → notification.

## Topics
| Topic | Producer | Consumers | Key |
|---|---|---|---|
| user.registered | user | notification | userId |
| user.password-reset-requested | user | notification | userId |
| order.created | order | payment, notification | orderId |
| order.cancelled | order | payment, notification | orderId |
| payment.completed | payment | order, notification | orderId |
| payment.failed | payment | order, notification | orderId |
| payment.refunded | payment | notification | orderId |
