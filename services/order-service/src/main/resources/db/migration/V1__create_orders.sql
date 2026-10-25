CREATE TABLE orders (
    id                 BIGINT        NOT NULL AUTO_INCREMENT,
    user_id            BIGINT        NOT NULL,
    status             VARCHAR(30)   NOT NULL,
    total_amount       DECIMAL(12, 2) NOT NULL,
    currency           CHAR(3)       NOT NULL,
    payment_method     VARCHAR(20)   NOT NULL,
    idempotency_key    VARCHAR(64)   NULL,
    -- shipping address snapshot (copied at checkout; later edits to the address book don't change past orders)
    ship_recipient     VARCHAR(120)  NOT NULL,
    ship_phone         VARCHAR(20)   NOT NULL,
    ship_line1         VARCHAR(200)  NOT NULL,
    ship_line2         VARCHAR(200)  NULL,
    ship_city          VARCHAR(100)  NOT NULL,
    ship_state         VARCHAR(100)  NOT NULL,
    ship_postal_code   VARCHAR(20)   NOT NULL,
    ship_country       VARCHAR(60)   NOT NULL,
    payment_reference  VARCHAR(64)   NULL,
    created_at         DATETIME(6)   NOT NULL,
    updated_at         DATETIME(6)   NOT NULL,
    version            BIGINT        NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_orders_user_idempotency UNIQUE (user_id, idempotency_key),
    CONSTRAINT ck_orders_total CHECK (total_amount >= 0),
    INDEX idx_orders_user_created (user_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE order_items (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    order_id     BIGINT        NOT NULL,
    product_id   BIGINT        NOT NULL,
    sku          VARCHAR(40)   NOT NULL,
    product_name VARCHAR(200)  NOT NULL,
    unit_price   DECIMAL(12, 2) NOT NULL,
    quantity     INT           NOT NULL,
    line_total   DECIMAL(12, 2) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE,
    CONSTRAINT ck_order_items_qty CHECK (quantity > 0),
    INDEX idx_order_items_order (order_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE order_status_history (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    order_id    BIGINT       NOT NULL,
    from_status VARCHAR(30)  NULL,
    to_status   VARCHAR(30)  NOT NULL,
    reason      VARCHAR(255) NULL,
    changed_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_osh_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE,
    INDEX idx_osh_order (order_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
