package com.bestpay.product.dto;

import com.bestpay.product.domain.ProductStatus;
import com.bestpay.product.domain.StockStatus;
import java.util.List;

public record AdminProductDetailResponse(
        Long id,
        Long categoryId,
        String categoryName,
        String name,
        String brand,
        String description,
        int basePrice,
        ProductStatus status,
        boolean featured,
        List<Image> images,
        List<Option> options,
        StockStatus stockStatus) {

    /** @param key S3 키 (수정 요청의 imageKeys로 그대로 다시 보낸다) */
    public record Image(String key, String url) {
    }

    /**
     * 고객용과 달리 정확한 수량을 보여준다.
     *
     * @param price   기본가 + 추가금
     * @param version 재고 낙관적 락 값. 재고를 고칠 때 그대로 보내면 그 사이 다른 곳에서 바뀐 경우 CONCURRENT_MODIFICATION
     */
    public record Option(
            Long id,
            String name,
            String barcode,
            int extraPrice,
            int price,
            int quantity,
            int lowStockThreshold,
            boolean soldOut,
            StockStatus stockStatus,
            long version) {
    }
}
