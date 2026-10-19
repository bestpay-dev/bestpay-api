package com.bestpay.product.dto;

import com.bestpay.product.domain.ProductStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 상품 등록·수정 공통 요청. 수정은 전체 교체(PUT)다.
 *
 * @param featured  비우면 false
 * @param status    비우면 ON_SALE
 * @param options   옵션이 없는 상품도 이름이 "기본"인 옵션 하나를 보낸다. 수정 시 목록에 없는 기존 옵션은 삭제된다.
 * @param imageKeys 업로드한 이미지의 S3 키(순서대로). 수정 시 비우면(null) 기존 이미지를 유지하고, 빈 목록이면 모두 삭제
 */
public record AdminProductRequest(
        @NotNull Long categoryId,
        @NotBlank @Size(max = 200) String name,
        @Size(max = 100) String brand,
        @Size(max = 5000) String description,
        @NotNull @Min(0) @Max(10_000_000) Integer basePrice,
        Boolean featured,
        ProductStatus status,
        @NotEmpty @Size(max = 50) List<@Valid Option> options,
        @Size(max = 10) List<@NotBlank @Size(max = 255) String> imageKeys) {

    /**
     * @param id                 수정 시 기존 옵션 id. 비우면 새 옵션
     * @param barcode            비우면 바코드 없음. 같은 바코드는 한 번만 등록할 수 있다
     * @param quantity           새 옵션의 처음 재고(기본 0). 기존 옵션의 재고는 여기서 바뀌지 않는다 → PATCH /admin/inventories/{optionId}
     * @param lowStockThreshold  새 옵션의 소량 기준(기본 3)
     */
    public record Option(
            Long id,
            @NotBlank @Size(max = 100) String name,
            @Size(max = 50) @Pattern(regexp = "^[0-9A-Za-z\\-]*$", message = "바코드는 영문, 숫자, 하이픈만 쓸 수 있습니다") String barcode,
            @NotNull @Min(0) @Max(10_000_000) Integer extraPrice,
            @Schema(description = "새 옵션의 처음 재고") @Min(0) @Max(99_999) Integer quantity,
            @Min(0) @Max(9_999) Integer lowStockThreshold) {

        /** 빈 문자열은 바코드 없음으로 본다. */
        public String barcodeOrNull() {
            return barcode == null || barcode.isBlank() ? null : barcode.strip();
        }
    }

    public boolean featuredOrDefault() {
        return Boolean.TRUE.equals(featured);
    }

    public ProductStatus statusOrDefault() {
        return status == null ? ProductStatus.ON_SALE : status;
    }
}
