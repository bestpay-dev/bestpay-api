package com.bestpay.order.domain;

public enum OrderItemStatus {
    NORMAL,
    /** 수락할 때 품절이라 이 품목만 환불 */
    SOLD_OUT_CANCELED
}
