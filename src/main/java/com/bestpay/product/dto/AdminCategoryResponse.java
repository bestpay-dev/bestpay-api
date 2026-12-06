package com.bestpay.product.dto;

import java.util.List;

/** 관리자용 카테고리: 숨김 카테고리도 포함한다. */
public record AdminCategoryResponse(
        Long id, Long parentId, String name, int sortOrder, boolean visible, List<AdminCategoryResponse> children) {
}
