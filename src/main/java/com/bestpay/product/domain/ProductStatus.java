package com.bestpay.product.domain;

public enum ProductStatus {
    /** 판매 중 (고객에게 노출) */
    ON_SALE,
    /** 숨김 (사장님이 잠시 내림) */
    HIDDEN,
    /** 단종 */
    DISCONTINUED
}
