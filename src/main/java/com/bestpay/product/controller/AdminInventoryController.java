package com.bestpay.product.controller;

import com.bestpay.global.response.ApiResponse;
import com.bestpay.product.dto.AdminInventoryRequest;
import com.bestpay.product.dto.AdminInventoryResponse;
import com.bestpay.product.service.AdminInventoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/inventories")
@RequiredArgsConstructor
@Tag(name = "관리자 - 재고", description = "사장님(ADMIN) 전용")
public class AdminInventoryController {

    private final AdminInventoryService adminInventoryService;

    @PatchMapping("/{optionId}")
    @Operation(summary = "재고 수정 (수량·품절·소량 기준)",
            description = "보낸 항목만 바뀝니다. 상세 조회에서 받은 version을 함께 보내면, 그 사이 다른 곳에서 재고가 바뀐 경우 409(CONCURRENT_MODIFICATION)로 막습니다.")
    public ApiResponse<AdminInventoryResponse> update(
            @PathVariable Long optionId, @Valid @RequestBody AdminInventoryRequest request) {
        return ApiResponse.ok(adminInventoryService.update(optionId, request));
    }
}
