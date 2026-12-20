package com.bestpay.store.controller;

import com.bestpay.global.response.ApiResponse;
import com.bestpay.store.dto.StoreResponse;
import com.bestpay.store.service.StoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/store")
@RequiredArgsConstructor
@Tag(name = "매장", description = "매장 안내와 영업 상태")
public class StoreController {

    private final StoreService storeService;

    @Operation(summary = "매장 정보 조회", description = "위치(지도 좌표), 영업시간, 영업·주문 접수 상태. 로그인 불필요.")
    @SecurityRequirements
    @GetMapping
    public ApiResponse<StoreResponse> get() {
        return ApiResponse.ok(storeService.getStore());
    }
}
