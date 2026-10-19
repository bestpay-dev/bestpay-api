package com.bestpay.product.controller;

import com.bestpay.global.response.ApiResponse;
import com.bestpay.product.dto.CategoryResponse;
import com.bestpay.product.service.ProductQueryService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final ProductQueryService productQueryService;

    @GetMapping
    public ApiResponse<List<CategoryResponse>> categories() {
        return ApiResponse.ok(productQueryService.getCategoryTree());
    }
}
