package com.bestpay.product.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 상위 카테고리는 바꿀 수 없다 (옮기려면 새로 만들고 상품을 옮긴다). */
public record AdminCategoryUpdateRequest(
        @NotBlank @Size(max = 50) String name,
        @NotNull @Min(0) @Max(9999) Integer sortOrder,
        @NotNull Boolean visible) {
}
