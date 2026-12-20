package com.bestpay.store.controller;

import com.bestpay.global.response.ApiResponse;
import com.bestpay.store.dto.AdminStoreSettingsRequest;
import com.bestpay.store.dto.AdminStoreSettingsResponse;
import com.bestpay.store.service.StoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/settings")
@RequiredArgsConstructor
@Tag(name = "관리자 · 매장 설정", description = "매장 정보, 영업시간, 휴무일, 픽업 규칙, 주문 일시중지")
public class AdminStoreSettingsController {

    private final StoreService storeService;

    @Operation(summary = "매장 설정 조회")
    @GetMapping
    public ApiResponse<AdminStoreSettingsResponse> get() {
        return ApiResponse.ok(storeService.getSettings());
    }

    @Operation(summary = "매장 설정 저장", description = "전체 교체입니다. 조회한 값을 바꿔서 그대로 보내세요.")
    @PutMapping
    public ApiResponse<AdminStoreSettingsResponse> update(@Valid @RequestBody AdminStoreSettingsRequest request) {
        return ApiResponse.ok(storeService.updateSettings(request));
    }
}
