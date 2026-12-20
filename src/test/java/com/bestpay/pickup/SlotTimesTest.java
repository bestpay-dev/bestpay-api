package com.bestpay.pickup;

import static org.assertj.core.api.Assertions.assertThat;

import com.bestpay.pickup.domain.SlotTimes;
import com.bestpay.store.domain.DayHours;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class SlotTimesTest {

    @Test
    void 마감을_넘는_슬롯은_만들지_않는다() {
        DayHours hours = new DayHours(LocalTime.of(9, 0), LocalTime.of(10, 0));
        assertThat(SlotTimes.of(hours, 30)).containsExactly(LocalTime.of(9, 0), LocalTime.of(9, 30));
        assertThat(SlotTimes.of(hours, 45)).containsExactly(LocalTime.of(9, 0));
        assertThat(SlotTimes.of(hours, 90)).isEmpty();
    }

    @Test
    void 자정_직전까지_영업해도_되감기지_않고_휴무면_비어_있다() {
        DayHours late = new DayHours(LocalTime.of(22, 0), LocalTime.of(23, 59));
        assertThat(SlotTimes.of(late, 60)).containsExactly(LocalTime.of(22, 0));
        assertThat(SlotTimes.of(null, 30)).isEmpty();
    }
}
