package com.bestpay.product.dto;

import com.bestpay.product.domain.ProductStatus;
import com.bestpay.product.domain.StockStatus;

public record AdminProductSummaryResponse(
        Long id,
        String name,
        String brand,
        Long categoryId,
        String categoryName,
        int basePrice,
        ProductStatus status,
        boolean featured,
        int optionCount,
        StockStatus stockStatus,
        String thumbnailUrl) {
}
