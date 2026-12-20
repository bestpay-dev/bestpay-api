package com.bestpay.cart.dto;

import java.util.List;

/**
 * @param totalAmount   주문할 수 있는(AVAILABLE) 항목의 합계
 * @param totalQuantity 주문할 수 있는(AVAILABLE) 항목의 수량 합
 */
public record CartResponse(List<Item> items, int totalAmount, int totalQuantity) {

    /**
     * @param price  옵션 1개 가격 (기본가 + 추가금, 현재 가격)
     * @param amount price × quantity
     */
    public record Item(
            Long id,
            Long productId,
            String productName,
            Long optionId,
            String optionName,
            String imageUrl,
            int price,
            int quantity,
            int amount,
            CartItemStatus status) {
    }
}
