package com.bestpay.product.controller;

import com.bestpay.global.response.ApiResponse;
import com.bestpay.product.dto.CategoryResponse;
import com.bestpay.product.service.ProductQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/categories")
@RequiredArgsConstructor
@SecurityRequirements   // 로그인 없이 호출 가능 (Swagger에 자물쇠 표시 안 함)
@Tag(name = "카테고리", description = "로그인 없이 조회 가능")
public class CategoryController {

    private final ProductQueryService productQueryService;

    @Operation(summary = "카테고리 트리", description = "보이는 카테고리를 2단계 트리로 돌려줍니다.")
    @GetMapping
    public ApiResponse<List<CategoryResponse>> categories() {
        return ApiResponse.ok(productQueryService.getCategoryTree());
    }
}
