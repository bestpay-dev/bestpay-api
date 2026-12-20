package com.bestpay.pickup.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * @param orderingPaused 주문 일시중지 중이면 모든 슬롯의 available이 false
 * @param slots          아직 지나지 않은 시간. 마감된 시간도 화면에 표시할 수 있게 함께 내려준다.
 */
public record PickupSlotsResponse(LocalDate date, boolean orderingPaused, List<Slot> slots) {

    public record Slot(Long id, @JsonFormat(pattern = "HH:mm") LocalTime time, boolean available) {
    }
}
