package com.bestpay.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param parentId  비우면 최상위 카테고리. 카테고리는 2단계까지라 하위 카테고리 밑에는 만들 수 없다.
 * @param sortOrder 작을수록 먼저 보인다. 비우면 0
 */
public record AdminCategoryCreateRequest(
        Long parentId,
        @NotBlank @Size(max = 50) String name,
        @Schema(example = "1") @Min(0) @Max(9999) Integer sortOrder) {

    public int sortOrderOrDefault() {
        return sortOrder == null ? 0 : sortOrder;
    }
}
