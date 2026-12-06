package com.bestpay.product.dto;

import com.bestpay.product.domain.StockStatus;

/**
 * @param price        옵션 중 가장 낮은 판매가 (원)
 * @param thumbnailUrl 첫 번째 이미지, 없으면 null
 */
public record ProductSummaryResponse(
        Long id,
        String name,
        String brand,
        int price,
        String thumbnailUrl,
        StockStatus stockStatus,
        boolean featured) {
}
