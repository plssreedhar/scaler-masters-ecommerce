# payment-service

Port **8084** · DB **payment_db** · Consumes **order.created**, **order.cancelled** ·
Produces **payment.completed**, **payment.failed**, **payment.refunded**

## Endpoint
| Method | Path | Auth | Notes |
|---|---|---|---|
| GET | `/api/v1/payments/orders/{orderId}` | JWT (owner or ADMIN) | receipt + transaction log; others' → 404 |

Payments are created **only by events** — there is no "pay" endpoint; checkout in order-service triggers it.

## Mock provider rules (deterministic, for demo + tests)
| Condition | Result |
|---|---|
| amount > `PAYMENT_MOCK_MAX_AMOUNT` (default 100000.00) | declined: "Amount exceeds limit…" → `payment.failed` |
| amount ≤ 0 | declined |
| method = COD | approved, txn id `cod_…` |
| otherwise | approved after `PAYMENT_MOCK_LATENCY` (default 200 ms), txn id `mock_txn_…` |

`PaymentProvider` is an interface — a Razorpay/Stripe adapter replaces `MockPaymentProvider` without touching the service.

## Flow
```mermaid
sequenceDiagram
    participant K as Kafka
    participant P as payment-service
    participant G as PaymentProvider (mock)
    participant DB as payment_db
    K->>P: order.created {orderId, totalAmount, paymentMethod}
    P->>DB: payment for orderId exists?
    alt redelivery
      P-->>K: re-publish original result (never charge twice)
    else first time
      P->>G: charge(paymentRef, amount)   (outside DB tx)
      P->>DB: INSERT payment + CHARGE txn (unique order_id)
      P-->>K: payment.completed | payment.failed (after commit)
    end
    K->>P: order.cancelled {previousStatus: PAID}
    P->>G: refund(providerTxnId)
    P->>DB: status REFUNDED + REFUND txn
    P-->>K: payment.refunded
```

## ER diagram
```mermaid
erDiagram
    PAYMENTS ||--|{ PAYMENT_TRANSACTIONS : logs
    PAYMENTS {
      BIGINT id PK
      VARCHAR payment_ref UK "pay_…"
      BIGINT order_id UK "one payment per order"
      BIGINT user_id
      DECIMAL amount
      CHAR currency
      VARCHAR method
      VARCHAR status "COMPLETED | FAILED | REFUNDED"
      VARCHAR failure_reason
      VARCHAR provider
      VARCHAR provider_txn_id
      DATETIME created_at
      DATETIME updated_at
      BIGINT version
    }
    PAYMENT_TRANSACTIONS {
      BIGINT id PK
      BIGINT payment_id FK
      VARCHAR type "CHARGE | REFUND"
      VARCHAR outcome "SUCCESS | FAILURE"
      DECIMAL amount
      VARCHAR detail
      DATETIME created_at
    }
```

## Key decisions
- **Exactly-once effect on at-least-once delivery:** unique `order_id` + check-then-charge; redelivered events re-publish
  the stored result so order-service still converges. Kafka key = orderId keeps one order's events in one partition (ordered).
- **Provider call outside the DB transaction**; outcome persisted afterwards. Residual risk (crash between charge and
  insert) is handled in production by passing `paymentRef` as the gateway's idempotency key — documented.
- **Append-only transaction log** (`payment_transactions`) for audit (PRD 5.2), receipt endpoint (PRD 5.3).
- **Refund only when money was captured** (`previousStatus=PAID`), idempotent by status.

## Tests
`MockPaymentProviderTest` (rules), `PaymentServiceTest` (charge, decline, no double charge, refund, idempotent refund,
ownership), `PaymentControllerTest` (401/200/404), `PaymentServiceApplicationIT` (MySQL + Kafka: completed, redelivery → 1 row,
declined → failed, cancel PAID → refunded).
