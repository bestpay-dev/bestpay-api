-- BestPay 초기 스키마 (docs/DESIGN.md 5장)
-- 상태값은 ENUM 대신 VARCHAR로 저장한다. (값 추가 시 ALTER 불필요, JPA @Enumerated(STRING)으로 매핑)
-- 금액은 모두 원 단위 INT.

-- ---------------------------------------------------------------
-- 매장
-- ---------------------------------------------------------------
CREATE TABLE stores (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    name        VARCHAR(100) NOT NULL,
    phone       VARCHAR(20),
    address     VARCHAR(255),
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE store_settings (
    store_id            BIGINT      NOT NULL,
    business_hours      JSON        NOT NULL COMMENT '요일별 오픈/마감 {"MON":{"open":"09:00","close":"21:00"},...}',
    holidays            JSON        NOT NULL COMMENT '휴무일 ["2026-12-25", ...]',
    slot_interval_min   INT         NOT NULL DEFAULT 30,
    slot_max_orders     INT         NOT NULL DEFAULT 5,
    auto_reject_min     INT         NOT NULL DEFAULT 10,
    is_ordering_paused  BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at          DATETIME(6) NOT NULL,
    updated_at          DATETIME(6) NOT NULL,
    PRIMARY KEY (store_id),
    CONSTRAINT fk_store_settings_store FOREIGN KEY (store_id) REFERENCES stores (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------
-- 회원
-- ---------------------------------------------------------------
CREATE TABLE users (
    id                BIGINT      NOT NULL AUTO_INCREMENT,
    name              VARCHAR(50),
    phone             VARCHAR(20),
    role              VARCHAR(20) NOT NULL COMMENT 'CUSTOMER, ADMIN, SUPER_ADMIN',
    status            VARCHAR(20) NOT NULL COMMENT 'ACTIVE, WITHDRAWN',
    marketing_agreed  BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at        DATETIME(6) NOT NULL,
    updated_at        DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_phone (phone)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE social_accounts (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    user_id           BIGINT       NOT NULL,
    provider          VARCHAR(20)  NOT NULL COMMENT 'KAKAO, NAVER, APPLE',
    provider_user_id  VARCHAR(100) NOT NULL,
    created_at        DATETIME(6)  NOT NULL,
    updated_at        DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_social_accounts_provider (provider, provider_user_id),
    CONSTRAINT fk_social_accounts_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------
-- 상품
-- ---------------------------------------------------------------
CREATE TABLE categories (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    store_id    BIGINT       NOT NULL,
    parent_id   BIGINT,
    name        VARCHAR(50)  NOT NULL,
    sort_order  INT          NOT NULL DEFAULT 0,
    is_visible  BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_categories_store_parent (store_id, parent_id, sort_order),
    CONSTRAINT fk_categories_store FOREIGN KEY (store_id) REFERENCES stores (id),
    CONSTRAINT fk_categories_parent FOREIGN KEY (parent_id) REFERENCES categories (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE products (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    store_id     BIGINT       NOT NULL,
    category_id  BIGINT       NOT NULL,
    name         VARCHAR(200) NOT NULL,
    brand        VARCHAR(100),
    description  TEXT,
    base_price   INT          NOT NULL,
    status       VARCHAR(20)  NOT NULL COMMENT 'ON_SALE, HIDDEN, DISCONTINUED',
    is_featured  BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at   DATETIME(6)  NOT NULL,
    updated_at   DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_products_store_category (store_id, category_id, status),
    FULLTEXT KEY ft_products_name_brand (name, brand) WITH PARSER ngram,
    CONSTRAINT fk_products_store FOREIGN KEY (store_id) REFERENCES stores (id),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories (id),
    CONSTRAINT ck_products_base_price CHECK (base_price >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- 실제 판매 단위(SKU). 옵션이 없는 상품도 '기본' 옵션 1개를 가진다.
CREATE TABLE product_options (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    product_id   BIGINT       NOT NULL,
    option_name  VARCHAR(100) NOT NULL,
    barcode      VARCHAR(50),
    extra_price  INT          NOT NULL DEFAULT 0,
    created_at   DATETIME(6)  NOT NULL,
    updated_at   DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_product_options_barcode (barcode),
    KEY idx_product_options_product (product_id),
    CONSTRAINT fk_product_options_product FOREIGN KEY (product_id) REFERENCES products (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE inventories (
    option_id            BIGINT      NOT NULL,
    quantity             INT         NOT NULL DEFAULT 0,
    low_stock_threshold  INT         NOT NULL DEFAULT 3,
    is_sold_out          BOOLEAN     NOT NULL DEFAULT FALSE,
    version              BIGINT      NOT NULL DEFAULT 0 COMMENT '낙관적 락',
    created_at           DATETIME(6) NOT NULL,
    updated_at           DATETIME(6) NOT NULL,
    PRIMARY KEY (option_id),
    CONSTRAINT fk_inventories_option FOREIGN KEY (option_id) REFERENCES product_options (id),
    CONSTRAINT ck_inventories_quantity CHECK (quantity >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE product_images (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    product_id  BIGINT       NOT NULL,
    s3_key      VARCHAR(255) NOT NULL,
    sort_order  INT          NOT NULL DEFAULT 0,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_product_images_product (product_id, sort_order),
    CONSTRAINT fk_product_images_product FOREIGN KEY (product_id) REFERENCES products (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------
-- 장바구니
-- ---------------------------------------------------------------
CREATE TABLE cart_items (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    user_id     BIGINT      NOT NULL,
    option_id   BIGINT      NOT NULL,
    quantity    INT         NOT NULL,
    created_at  DATETIME(6) NOT NULL,
    updated_at  DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_cart_items_user_option (user_id, option_id),
    CONSTRAINT fk_cart_items_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_cart_items_option FOREIGN KEY (option_id) REFERENCES product_options (id),
    CONSTRAINT ck_cart_items_quantity CHECK (quantity > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------
-- 픽업 슬롯
-- ---------------------------------------------------------------
CREATE TABLE pickup_slots (
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    store_id        BIGINT      NOT NULL,
    slot_date       DATE        NOT NULL,
    start_time      TIME        NOT NULL,
    max_orders      INT         NOT NULL,
    reserved_count  INT         NOT NULL DEFAULT 0,
    created_at      DATETIME(6) NOT NULL,
    updated_at      DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_pickup_slots_store_time (store_id, slot_date, start_time),
    CONSTRAINT fk_pickup_slots_store FOREIGN KEY (store_id) REFERENCES stores (id),
    CONSTRAINT ck_pickup_slots_capacity CHECK (reserved_count >= 0 AND reserved_count <= max_orders)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------
-- 주문 / 결제
-- ---------------------------------------------------------------
CREATE TABLE orders (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    order_no         VARCHAR(30)  NOT NULL COMMENT '외부 노출용 / 토스 orderId, 예: BP20261017-0001',
    store_id         BIGINT       NOT NULL,
    user_id          BIGINT       NOT NULL,
    pickup_slot_id   BIGINT       NOT NULL,
    pickup_code      CHAR(4)      NOT NULL,
    status           VARCHAR(20)  NOT NULL COMMENT 'PENDING_PAYMENT, PAID, ACCEPTED, READY, PICKED_UP, CANCELED, REJECTED, EXPIRED, NO_SHOW',
    total_amount     INT          NOT NULL,
    refunded_amount  INT          NOT NULL DEFAULT 0,
    request_memo     VARCHAR(300),
    paid_at          DATETIME(6),
    accepted_at      DATETIME(6),
    ready_at         DATETIME(6),
    picked_up_at     DATETIME(6),
    created_at       DATETIME(6)  NOT NULL,
    updated_at       DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_orders_order_no (order_no),
    KEY idx_orders_store_status_created (store_id, status, created_at),
    KEY idx_orders_user_created (user_id, created_at),
    CONSTRAINT fk_orders_store FOREIGN KEY (store_id) REFERENCES stores (id),
    CONSTRAINT fk_orders_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_orders_pickup_slot FOREIGN KEY (pickup_slot_id) REFERENCES pickup_slots (id),
    CONSTRAINT ck_orders_amount CHECK (total_amount >= 0 AND refunded_amount >= 0 AND refunded_amount <= total_amount)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- 주문 당시 상품명/가격을 스냅샷으로 저장
CREATE TABLE order_items (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    order_id      BIGINT       NOT NULL,
    option_id     BIGINT       NOT NULL,
    product_name  VARCHAR(200) NOT NULL,
    option_name   VARCHAR(100) NOT NULL,
    unit_price    INT          NOT NULL,
    quantity      INT          NOT NULL,
    status        VARCHAR(20)  NOT NULL COMMENT 'NORMAL, SOLD_OUT_CANCELED',
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_order_items_order (order_id),
    CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_order_items_option FOREIGN KEY (option_id) REFERENCES product_options (id),
    CONSTRAINT ck_order_items_quantity CHECK (quantity > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE payments (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    order_id      BIGINT       NOT NULL,
    payment_key   VARCHAR(200) NOT NULL COMMENT '토스페이먼츠 paymentKey (웹훅 멱등 처리 기준)',
    method        VARCHAR(30),
    amount        INT          NOT NULL,
    status        VARCHAR(20)  NOT NULL COMMENT 'DONE, PARTIAL_CANCELED, CANCELED',
    approved_at   DATETIME(6),
    raw_response  JSON,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_payments_payment_key (payment_key),
    KEY idx_payments_order (order_id),
    CONSTRAINT fk_payments_order FOREIGN KEY (order_id) REFERENCES orders (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE order_status_history (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    order_id     BIGINT       NOT NULL,
    from_status  VARCHAR(20),
    to_status    VARCHAR(20)  NOT NULL,
    changed_by   BIGINT       COMMENT 'NULL이면 시스템(스케줄러/웹훅)',
    reason       VARCHAR(300),
    created_at   DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_order_status_history_order (order_id, created_at),
    CONSTRAINT fk_order_status_history_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_order_status_history_user FOREIGN KEY (changed_by) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------
-- 알림
-- ---------------------------------------------------------------
CREATE TABLE notification_logs (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    user_id        BIGINT,
    order_id       BIGINT,
    channel        VARCHAR(20)  NOT NULL COMMENT 'ALIMTALK, SMS',
    template_code  VARCHAR(50)  NOT NULL,
    receiver       VARCHAR(20)  NOT NULL,
    status         VARCHAR(20)  NOT NULL COMMENT 'PENDING, SENT, FAILED',
    retry_count    INT          NOT NULL DEFAULT 0,
    error_message  VARCHAR(500),
    sent_at        DATETIME(6),
    created_at     DATETIME(6)  NOT NULL,
    updated_at     DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_notification_logs_status (status, created_at),
    CONSTRAINT fk_notification_logs_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_notification_logs_order FOREIGN KEY (order_id) REFERENCES orders (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------
-- 초기 데이터: 샘플 매장
-- ---------------------------------------------------------------
INSERT INTO stores (id, name, created_at, updated_at)
VALUES (1, '샘플 문구점', NOW(6), NOW(6));

INSERT INTO store_settings (store_id, business_hours, holidays, created_at, updated_at)
VALUES (1,
        '{"MON":{"open":"09:00","close":"21:00"},"TUE":{"open":"09:00","close":"21:00"},"WED":{"open":"09:00","close":"21:00"},"THU":{"open":"09:00","close":"21:00"},"FRI":{"open":"09:00","close":"21:00"},"SAT":{"open":"10:00","close":"20:00"},"SUN":null}',
        '[]',
        NOW(6), NOW(6));
