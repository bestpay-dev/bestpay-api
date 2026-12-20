package com.bestpay.cart.dto;

import com.bestpay.cart.domain.CartItem;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CartItemAddRequest(
        @NotNull Long optionId,
        @NotNull @Min(1) @Max(CartItem.MAX_QUANTITY) Integer quantity) {
}
