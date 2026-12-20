package com.bestpay.order.dto;

import com.bestpay.cart.domain.CartItem;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** 금액은 받지 않는다. 서버가 지금의 상품 가격으로 계산한다. */
public record OrderCreateRequest(
        @NotNull Long pickupSlotId,
        @NotEmpty @Size(max = 100) List<@NotNull @Valid Item> items,
        @Size(max = 300) String requestMemo) {

    public record Item(
            @NotNull Long optionId,
            @NotNull @Min(1) @Max(CartItem.MAX_QUANTITY) Integer quantity) {
    }
}
