package com.bestpay.store.domain;

import java.time.DayOfWeek;

/** 영업시간 JSON의 요일 키. 순서는 {@link DayOfWeek}와 같다. */
public enum Weekday {
    MON, TUE, WED, THU, FRI, SAT, SUN;

    public static Weekday of(DayOfWeek day) {
        return values()[day.ordinal()];
    }
}
