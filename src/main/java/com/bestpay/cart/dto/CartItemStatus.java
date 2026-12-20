package com.bestpay.cart.dto;

/** 장바구니에 담긴 상품을 지금 주문할 수 있는지. */
public enum CartItemStatus {
    AVAILABLE,
    SOLD_OUT,
    /** 사장님이 숨기거나 단종해 더 이상 팔지 않음 */
    NOT_ON_SALE
}
