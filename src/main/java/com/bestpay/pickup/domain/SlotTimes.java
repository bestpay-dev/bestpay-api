package com.bestpay.pickup.domain;

import com.bestpay.store.domain.DayHours;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public final class SlotTimes {

    private SlotTimes() {
    }

    /** 오픈 시각부터 간격마다. 시작 + 간격이 마감을 넘는 슬롯은 만들지 않는다. 휴무(null)면 없음. */
    public static List<LocalTime> of(DayHours hours, int intervalMin) {
        List<LocalTime> times = new ArrayList<>();
        if (hours == null) {
            return times;
        }
        // LocalTime은 자정에서 되감기므로 분 단위 정수로 센다.
        int close = hours.close().toSecondOfDay() / 60;
        for (int start = hours.open().toSecondOfDay() / 60; start + intervalMin <= close; start += intervalMin) {
            times.add(LocalTime.ofSecondOfDay(start * 60L));
        }
        return times;
    }
}
