package com.bestpay.product.dto;

import com.bestpay.product.domain.ProductStatus;
import jakarta.validation.constraints.NotNull;

/** 숨김(HIDDEN)·판매(ON_SALE)·단종(DISCONTINUED) 전환 */
public record AdminProductStatusRequest(@NotNull ProductStatus status) {
}
