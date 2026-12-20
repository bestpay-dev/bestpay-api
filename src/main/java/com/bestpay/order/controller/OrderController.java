package com.bestpay.order.controller;

import com.bestpay.global.response.ApiResponse;
import com.bestpay.global.response.PageResponse;
import com.bestpay.global.security.AuthUser;
import com.bestpay.order.dto.OrderCreateRequest;
import com.bestpay.order.dto.OrderResponse;
import com.bestpay.order.dto.OrderSummaryResponse;
import com.bestpay.order.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
@Tag(name = "주문", description = "로그인한 회원의 주문")
public class OrderController {

    private final OrderService orderService;

    @Operation(summary = "주문서 생성",
            description = "결제 대기(PENDING_PAYMENT) 주문을 만들고 픽업 자리를 잡습니다. 금액은 서버가 계산합니다.")
    @PostMapping
    public ApiResponse<OrderResponse> create(@AuthenticationPrincipal AuthUser authUser,
                                             @Valid @RequestBody OrderCreateRequest request) {
        return ApiResponse.ok(orderService.create(authUser.userId(), request));
    }

    @Operation(summary = "내 주문 목록", description = "최신순. page, size")
    @GetMapping
    public ApiResponse<PageResponse<OrderSummaryResponse>> list(
            @AuthenticationPrincipal AuthUser authUser,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.ok(orderService.getMyOrders(authUser.userId(), page, size));
    }

    @Operation(summary = "내 주문 상세")
    @GetMapping("/{orderNo}")
    public ApiResponse<OrderResponse> get(@AuthenticationPrincipal AuthUser authUser, @PathVariable String orderNo) {
        return ApiResponse.ok(orderService.getMyOrder(authUser.userId(), orderNo));
    }
}
