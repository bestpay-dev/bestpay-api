package com.bestpay.product.controller;

import com.bestpay.global.response.ApiResponse;
import com.bestpay.global.response.PageResponse;
import com.bestpay.product.dto.ProductDetailResponse;
import com.bestpay.product.dto.ProductSearchCondition;
import com.bestpay.product.dto.ProductSort;
import com.bestpay.product.dto.ProductSummaryResponse;
import com.bestpay.product.service.ProductQueryService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductQueryService productQueryService;

    /**
     * 상품 목록·검색.
     * 예: /api/v1/products?categoryId=1&q=볼펜&sort=PRICE_ASC&page=0&size=20
     */
    @GetMapping
    public ApiResponse<PageResponse<ProductSummaryResponse>> products(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) @Size(max = 50) String q,
            @RequestParam(required = false) Boolean featured,
            @RequestParam(required = false) ProductSort sort,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.ok(productQueryService.searchProducts(
                new ProductSearchCondition(categoryId, q, featured, sort), page, size));
    }

    @GetMapping("/{productId}")
    public ApiResponse<ProductDetailResponse> product(@PathVariable Long productId) {
        return ApiResponse.ok(productQueryService.getProduct(productId));
    }
}
