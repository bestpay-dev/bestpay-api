package com.bestpay.product.dto;

import org.springframework.data.domain.Sort;

/**
 * 상품 목록 정렬. 가격 정렬은 기본가 기준 (옵션 추가금 제외).
 */
public enum ProductSort {
    NEW(Sort.by(Sort.Order.desc("id"))),
    PRICE_ASC(Sort.by(Sort.Order.asc("basePrice"), Sort.Order.desc("id"))),
    PRICE_DESC(Sort.by(Sort.Order.desc("basePrice"), Sort.Order.desc("id"))),
    NAME(Sort.by(Sort.Order.asc("name"), Sort.Order.desc("id")));

    private final Sort sort;

    ProductSort(Sort sort) {
        this.sort = sort;
    }

    public Sort toSort() {
        return sort;
    }
}
