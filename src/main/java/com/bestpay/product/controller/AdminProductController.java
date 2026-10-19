package com.bestpay.product.controller;

import com.bestpay.global.response.ApiResponse;
import com.bestpay.global.response.PageResponse;
import com.bestpay.product.domain.ProductStatus;
import com.bestpay.product.dto.AdminBarcodeLookupResponse;
import com.bestpay.product.dto.AdminProductDetailResponse;
import com.bestpay.product.dto.AdminProductRequest;
import com.bestpay.product.dto.AdminProductStatusRequest;
import com.bestpay.product.dto.AdminProductSummaryResponse;
import com.bestpay.product.dto.ProductSort;
import com.bestpay.product.service.AdminProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/products")
@RequiredArgsConstructor
@Tag(name = "관리자 - 상품", description = "사장님(ADMIN) 전용. 숨김·단종 상품도 모두 다룹니다.")
public class AdminProductController {

    private final AdminProductService adminProductService;

    @GetMapping
    @Operation(summary = "상품 목록·검색", description = "status로 판매중/숨김/단종만 걸러 볼 수 있습니다. 최상위 categoryId는 하위 카테고리 상품까지 포함합니다.")
    public ApiResponse<PageResponse<AdminProductSummaryResponse>> products(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) @Size(max = 50) String q,
            @RequestParam(required = false) ProductStatus status,
            @RequestParam(required = false) ProductSort sort,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.ok(adminProductService.search(categoryId, q, status, sort, page, size));
    }

    @GetMapping("/{productId}")
    @Operation(summary = "상품 상세", description = "옵션별 정확한 재고 수량과 재고 version을 포함합니다.")
    public ApiResponse<AdminProductDetailResponse> product(@PathVariable Long productId) {
        return ApiResponse.ok(adminProductService.get(productId));
    }

    @GetMapping("/barcode/{code}")
    @Operation(summary = "바코드로 상품 찾기", description = "바코드 스캐너 입력용. 맞은 옵션 id(matchedOptionId)와 상품 전체를 돌려줍니다. 없으면 404.")
    public ApiResponse<AdminBarcodeLookupResponse> byBarcode(
            @PathVariable @Size(min = 1, max = 50) @Pattern(regexp = "^[0-9A-Za-z\\-]+$") String code) {
        return ApiResponse.ok(adminProductService.findByBarcode(code));
    }

    @PostMapping
    @Operation(summary = "상품 등록", description = "옵션이 필요 없는 상품도 이름이 '기본'인 옵션을 하나 보냅니다. 옵션마다 처음 재고(quantity)를 정할 수 있습니다.")
    public ApiResponse<AdminProductDetailResponse> create(@Valid @RequestBody AdminProductRequest request) {
        return ApiResponse.ok(adminProductService.create(request));
    }

    @PutMapping("/{productId}")
    @Operation(summary = "상품 수정 (전체 교체)",
            description = "옵션은 id가 있으면 수정, 없으면 새로 추가, 요청에 없는 기존 옵션은 삭제됩니다(주문·장바구니에 쓰인 옵션이면 409). "
                    + "기존 옵션의 재고는 여기서 바뀌지 않습니다. 재고는 PATCH /admin/inventories/{optionId}를 쓰세요.")
    public ApiResponse<AdminProductDetailResponse> update(
            @PathVariable Long productId, @Valid @RequestBody AdminProductRequest request) {
        return ApiResponse.ok(adminProductService.update(productId, request));
    }

    @PatchMapping("/{productId}/status")
    @Operation(summary = "판매 상태 변경 (숨김·판매·단종)", description = "잠시 내릴 때는 삭제하지 말고 HIDDEN으로 바꾸세요.")
    public ApiResponse<AdminProductDetailResponse> changeStatus(
            @PathVariable Long productId, @Valid @RequestBody AdminProductStatusRequest request) {
        return ApiResponse.ok(adminProductService.changeStatus(productId, request.status()));
    }

    @DeleteMapping("/{productId}")
    @Operation(summary = "상품 삭제", description = "주문이나 장바구니에 담긴 적 있는 상품은 삭제할 수 없습니다(409). 숨김 처리하세요.")
    public ApiResponse<Void> delete(@PathVariable Long productId) {
        adminProductService.delete(productId);
        return ApiResponse.ok();
    }
}
