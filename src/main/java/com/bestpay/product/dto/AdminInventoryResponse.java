package com.bestpay.product.dto;

import com.bestpay.product.domain.StockStatus;

public record AdminInventoryResponse(
        Long optionId, int quantity, int lowStockThreshold, boolean soldOut, StockStatus stockStatus, long version) {
}
