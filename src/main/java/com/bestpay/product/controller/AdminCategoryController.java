package com.bestpay.product.controller;

import com.bestpay.global.response.ApiResponse;
import com.bestpay.product.dto.AdminCategoryCreateRequest;
import com.bestpay.product.dto.AdminCategoryResponse;
import com.bestpay.product.dto.AdminCategoryUpdateRequest;
import com.bestpay.product.service.AdminCategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/categories")
@RequiredArgsConstructor
@Tag(name = "관리자 - 카테고리", description = "사장님(ADMIN) 전용. 카테고리는 2단계까지입니다.")
public class AdminCategoryController {

    private final AdminCategoryService adminCategoryService;

    @GetMapping
    @Operation(summary = "카테고리 트리 (숨김 포함)")
    public ApiResponse<List<AdminCategoryResponse>> categories() {
        return ApiResponse.ok(adminCategoryService.getTree());
    }

    @PostMapping
    @Operation(summary = "카테고리 등록", description = "parentId를 비우면 최상위. 같은 위치에 같은 이름은 만들 수 없습니다.")
    public ApiResponse<AdminCategoryResponse> create(@Valid @RequestBody AdminCategoryCreateRequest request) {
        return ApiResponse.ok(adminCategoryService.create(request));
    }

    @PutMapping("/{categoryId}")
    @Operation(summary = "카테고리 수정 (이름·순서·숨김)", description = "visible=false면 고객에게 이 카테고리와 하위 카테고리의 상품이 모두 보이지 않습니다.")
    public ApiResponse<AdminCategoryResponse> update(
            @PathVariable Long categoryId, @Valid @RequestBody AdminCategoryUpdateRequest request) {
        return ApiResponse.ok(adminCategoryService.update(categoryId, request));
    }

    @DeleteMapping("/{categoryId}")
    @Operation(summary = "카테고리 삭제", description = "하위 카테고리나 상품이 없을 때만 삭제됩니다. 그 외에는 숨김 처리하세요.")
    public ApiResponse<Void> delete(@PathVariable Long categoryId) {
        adminCategoryService.delete(categoryId);
        return ApiResponse.ok();
    }
}
