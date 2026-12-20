package com.bestpay.store.dto;

import com.bestpay.store.domain.DayHours;
import com.bestpay.store.domain.Weekday;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 고객용 매장 정보.
 *
 * @param open           지금이 영업시간인지 (주문 일시중지와는 별개)
 * @param orderingPaused 사장님이 주문을 잠시 멈췄는지
 * @param todayHours     오늘 영업시간, 휴무면 null
 * @param holidays       오늘 이후의 휴무일
 */
public record StoreResponse(
        String name,
        String phone,
        String address,
        String addressDetail,
        BigDecimal latitude,
        BigDecimal longitude,
        String locationNote,
        boolean open,
        boolean orderingPaused,
        DayHours todayHours,
        Map<Weekday, DayHours> businessHours,
        List<LocalDate> holidays) {
}
