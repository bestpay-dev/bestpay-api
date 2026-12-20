-- 주문번호(BP + 날짜 + 일련번호)의 매장·날짜별 마지막 번호
CREATE TABLE order_sequences (
    store_id    BIGINT NOT NULL,
    order_date  DATE   NOT NULL,
    last_no     INT    NOT NULL,
    PRIMARY KEY (store_id, order_date),
    CONSTRAINT fk_order_sequences_store FOREIGN KEY (store_id) REFERENCES stores (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
