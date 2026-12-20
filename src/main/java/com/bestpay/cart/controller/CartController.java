package com.bestpay.cart.controller;

import com.bestpay.cart.dto.CartItemAddRequest;
import com.bestpay.cart.dto.CartItemUpdateRequest;
import com.bestpay.cart.dto.CartResponse;
import com.bestpay.cart.service.CartService;
import com.bestpay.global.response.ApiResponse;
import com.bestpay.global.security.AuthUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/cart")
@RequiredArgsConstructor
@Tag(name = "장바구니", description = "로그인한 회원의 장바구니. 모든 응답은 변경 후의 장바구니 전체입니다.")
public class CartController {

    private final CartService cartService;

    @Operation(summary = "장바구니 조회", description = "품절·판매 중지 항목은 status로 표시하고 합계에서 뺍니다.")
    @GetMapping
    public ApiResponse<CartResponse> get(@AuthenticationPrincipal AuthUser authUser) {
        return ApiResponse.ok(cartService.getCart(authUser.userId()));
    }

    @Operation(summary = "장바구니에 담기", description = "이미 담긴 옵션이면 수량을 더합니다. 품절이면 OUT_OF_STOCK.")
    @PostMapping("/items")
    public ApiResponse<CartResponse> add(@AuthenticationPrincipal AuthUser authUser,
                                         @Valid @RequestBody CartItemAddRequest request) {
        return ApiResponse.ok(cartService.addItem(authUser.userId(), request.optionId(), request.quantity()));
    }

    @Operation(summary = "수량 변경")
    @PatchMapping("/items/{itemId}")
    public ApiResponse<CartResponse> update(@AuthenticationPrincipal AuthUser authUser,
                                            @PathVariable Long itemId,
                                            @Valid @RequestBody CartItemUpdateRequest request) {
        return ApiResponse.ok(cartService.changeQuantity(authUser.userId(), itemId, request.quantity()));
    }

    @Operation(summary = "삭제")
    @DeleteMapping("/items/{itemId}")
    public ApiResponse<CartResponse> remove(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long itemId) {
        return ApiResponse.ok(cartService.removeItem(authUser.userId(), itemId));
    }
}
