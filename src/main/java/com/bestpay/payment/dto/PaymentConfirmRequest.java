package com.bestpay.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 토스 결제창이 successUrl에 붙여 주는 값 그대로. orderId는 우리 주문번호다. */
public record PaymentConfirmRequest(
        @NotBlank @Size(max = 200) String paymentKey,
        @NotBlank @Size(max = 64) String orderId,
        @NotNull Integer amount) {
}
