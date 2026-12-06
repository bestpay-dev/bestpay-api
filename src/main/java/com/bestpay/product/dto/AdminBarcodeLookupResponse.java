package com.bestpay.product.dto;

/** 바코드를 스캔했을 때: 어떤 옵션이 맞았는지와 그 상품 전체 */
public record AdminBarcodeLookupResponse(Long matchedOptionId, AdminProductDetailResponse product) {
}
