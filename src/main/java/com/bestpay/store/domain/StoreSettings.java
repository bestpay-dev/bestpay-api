package com.bestpay.store.domain;

import com.bestpay.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 영업·픽업·주문 접수 규칙. 매장당 한 행. */
@Getter
@Entity
@Table(name = "store_settings")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StoreSettings extends BaseTimeEntity {

    @Id
    @Column(name = "store_id")
    private Long storeId;

    @Convert(converter = BusinessHoursConverter.class)
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "business_hours", nullable = false)
    private Map<Weekday, DayHours> businessHours;

    @Convert(converter = HolidaysConverter.class)
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<LocalDate> holidays;

    @Column(name = "slot_interval_min", nullable = false)
    private int slotIntervalMin;

    @Column(name = "slot_max_orders", nullable = false)
    private int slotMaxOrders;

    @Column(name = "auto_reject_min", nullable = false)
    private int autoRejectMin;

    @Column(name = "is_ordering_paused", nullable = false)
    private boolean orderingPaused;

    /** 빠진 요일은 휴무로 저장하고, 휴무일은 중복을 없애 날짜순으로 둔다. */
    public void update(Map<Weekday, DayHours> hours, List<LocalDate> holidays, int slotIntervalMin,
                       int slotMaxOrders, int autoRejectMin, boolean orderingPaused) {
        Map<Weekday, DayHours> week = new LinkedHashMap<>();
        for (Weekday day : Weekday.values()) {
            week.put(day, hours.get(day));
        }
        this.businessHours = week;
        this.holidays = holidays.stream().distinct().sorted().toList();
        this.slotIntervalMin = slotIntervalMin;
        this.slotMaxOrders = slotMaxOrders;
        this.autoRejectMin = autoRejectMin;
        this.orderingPaused = orderingPaused;
    }

    /** 그날의 영업시간. 휴무일이거나 쉬는 요일이면 null */
    public DayHours hoursOn(LocalDate date) {
        return holidays.contains(date) ? null : businessHours.get(Weekday.of(date.getDayOfWeek()));
    }

    /** 영업시간 기준. 주문 일시중지 여부는 따로 본다. */
    public boolean isOpenAt(LocalDateTime dateTime) {
        DayHours hours = hoursOn(dateTime.toLocalDate());
        return hours != null && hours.contains(dateTime.toLocalTime());
    }
}
