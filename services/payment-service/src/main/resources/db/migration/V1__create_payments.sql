CREATE TABLE payments (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    payment_ref    VARCHAR(40)   NOT NULL,
    order_id       BIGINT        NOT NULL,
    user_id        BIGINT        NOT NULL,
    amount         DECIMAL(12, 2) NOT NULL,
    currency       CHAR(3)       NOT NULL,
    method         VARCHAR(20)   NOT NULL,
    status         VARCHAR(20)   NOT NULL,
    failure_reason VARCHAR(255)  NULL,
    provider       VARCHAR(40)   NOT NULL,
    provider_txn_id VARCHAR(64)  NULL,
    created_at     DATETIME(6)   NOT NULL,
    updated_at     DATETIME(6)   NOT NULL,
    version        BIGINT        NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_payments_ref UNIQUE (payment_ref),
    -- one payment per order: the idempotency guarantee for redelivered order.created events
    CONSTRAINT uk_payments_order UNIQUE (order_id),
    INDEX idx_payments_user (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- Append-only transaction log (charge / refund attempts and outcomes)
CREATE TABLE payment_transactions (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    payment_id  BIGINT        NOT NULL,
    type        VARCHAR(10)   NOT NULL,
    outcome     VARCHAR(10)   NOT NULL,
    amount      DECIMAL(12, 2) NOT NULL,
    detail      VARCHAR(255)  NULL,
    created_at  DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_ptx_payment FOREIGN KEY (payment_id) REFERENCES payments (id),
    INDEX idx_ptx_payment (payment_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
