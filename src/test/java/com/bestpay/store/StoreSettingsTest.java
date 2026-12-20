package com.bestpay.store;

import static org.assertj.core.api.Assertions.assertThat;

import com.bestpay.store.domain.DayHours;
import com.bestpay.store.domain.StoreSettings;
import com.bestpay.store.domain.Weekday;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;

/** 영업 상태 계산. 2026-12-21은 월요일. */
class StoreSettingsTest {

    StoreSettings settings;

    @BeforeEach
    void setUp() throws Exception {
        var constructor = StoreSettings.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        settings = BeanUtils.instantiateClass(constructor);
        DayHours day = new DayHours(LocalTime.of(9, 0), LocalTime.of(21, 0));
        settings.update(Map.of(Weekday.MON, day, Weekday.TUE, day),
                List.of(LocalDate.of(2026, 12, 22)), 30, 5, 10, false);
    }

    @Test
    void 오픈_시각은_영업이고_마감_시각은_영업이_아니다() {
        assertThat(settings.isOpenAt(LocalDateTime.of(2026, 12, 21, 8, 59))).isFalse();
        assertThat(settings.isOpenAt(LocalDateTime.of(2026, 12, 21, 9, 0))).isTrue();
        assertThat(settings.isOpenAt(LocalDateTime.of(2026, 12, 21, 20, 59))).isTrue();
        assertThat(settings.isOpenAt(LocalDateTime.of(2026, 12, 21, 21, 0))).isFalse();
    }

    @Test
    void 휴무일과_쉬는_요일은_영업하지_않는다() {
        assertThat(settings.hoursOn(LocalDate.of(2026, 12, 22))).isNull();   // 휴무일(화)
        assertThat(settings.hoursOn(LocalDate.of(2026, 12, 23))).isNull();   // 설정에 없는 수요일
        assertThat(settings.hoursOn(LocalDate.of(2026, 12, 29))).isNotNull();
    }
}
