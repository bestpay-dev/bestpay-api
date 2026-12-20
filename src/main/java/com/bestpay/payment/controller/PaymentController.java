package com.bestpay.payment.controller;

import com.bestpay.global.response.ApiResponse;
import com.bestpay.global.security.AuthUser;
import com.bestpay.order.dto.OrderResponse;
import com.bestpay.payment.dto.PaymentConfirmRequest;
import com.bestpay.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
@Tag(name = "결제", description = "토스페이먼츠 결제 승인")
public class PaymentController {

    private final PaymentService paymentService;

    @Operation(summary = "결제 승인",
            description = "결제창에서 돌아온 paymentKey·orderId·amount를 확인하고 승인합니다. 같은 요청을 다시 보내도 됩니다.")
    @PostMapping("/confirm")
    public ApiResponse<OrderResponse> confirm(@AuthenticationPrincipal AuthUser authUser,
                                              @Valid @RequestBody PaymentConfirmRequest request) {
        return ApiResponse.ok(paymentService.confirm(authUser.userId(), request));
    }
}
