package com.bestpay.product.dto;

import com.bestpay.product.domain.StockStatus;
import java.util.List;

public record ProductDetailResponse(
        Long id,
        Long categoryId,
        String categoryName,
        String name,
        String brand,
        String description,
        int basePrice,
        List<String> imageUrls,
        List<Option> options,
        StockStatus stockStatus) {

    /**
     * @param price 기본가 + 옵션 추가금
     */
    public record Option(Long id, String name, int price, StockStatus stockStatus) {
    }
}
