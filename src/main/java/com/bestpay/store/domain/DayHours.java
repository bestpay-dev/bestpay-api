package com.bestpay.store.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.time.LocalTime;

/** 하루 영업시간. 자정을 넘기는 영업은 지원하지 않는다. */
public record DayHours(
        @NotNull @JsonFormat(pattern = "HH:mm") LocalTime open,
        @NotNull @JsonFormat(pattern = "HH:mm") LocalTime close) {

    @JsonIgnore
    @AssertTrue(message = "마감 시간은 오픈 시간보다 뒤여야 합니다.")
    public boolean isOpenBeforeClose() {
        return open == null || close == null || open.isBefore(close);
    }

    /** 오픈 시각은 포함, 마감 시각은 제외 */
    public boolean contains(LocalTime time) {
        return !time.isBefore(open) && time.isBefore(close);
    }
}
