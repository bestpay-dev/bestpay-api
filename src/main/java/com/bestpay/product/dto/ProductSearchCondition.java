package com.bestpay.product.dto;

import org.springframework.util.StringUtils;

/**
 * @param categoryId 최상위 카테고리면 하위 카테고리 상품까지 포함
 * @param q          상품명·브랜드 검색어
 * @param featured   true면 메인 노출(인기) 상품만
 */
public record ProductSearchCondition(Long categoryId, String q, Boolean featured, ProductSort sort) {

    public boolean hasKeyword() {
        return StringUtils.hasText(q);
    }

    public ProductSort sortOrDefault() {
        return sort == null ? ProductSort.NEW : sort;
    }
}
