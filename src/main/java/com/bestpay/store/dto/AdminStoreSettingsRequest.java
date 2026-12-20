package com.bestpay.store.dto;

import com.bestpay.store.domain.DayHours;
import com.bestpay.store.domain.Weekday;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 전체 교체. 생략한 선택 항목(전화번호, 주소, 좌표 등)은 비워지고, businessHours에서 빠진 요일은 휴무가 된다.
 */
public record AdminStoreSettingsRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 20) @Pattern(regexp = "[0-9+ -]*", message = "전화번호는 숫자와 -만 입력할 수 있습니다.") String phone,
        @Size(max = 255) String address,
        @Size(max = 100) String addressDetail,
        @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
        @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
        @Size(max = 255) String locationNote,
        @NotNull Map<Weekday, @Valid DayHours> businessHours,
        @NotNull @Size(max = 100) List<@NotNull LocalDate> holidays,
        @NotNull @Min(10) @Max(120) Integer slotIntervalMin,
        @NotNull @Min(1) @Max(100) Integer slotMaxOrders,
        @NotNull @Min(1) @Max(60) Integer autoRejectMin,
        @NotNull Boolean orderingPaused) {

    @AssertTrue(message = "위도와 경도는 함께 입력해야 합니다.")
    public boolean isCoordinatesPaired() {
        return (latitude == null) == (longitude == null);
    }
}
