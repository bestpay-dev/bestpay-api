package com.bestpay.store.dto;

import com.bestpay.store.domain.DayHours;
import com.bestpay.store.domain.Store;
import com.bestpay.store.domain.StoreSettings;
import com.bestpay.store.domain.Weekday;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record AdminStoreSettingsResponse(
        String name,
        String phone,
        String address,
        String addressDetail,
        BigDecimal latitude,
        BigDecimal longitude,
        String locationNote,
        Map<Weekday, DayHours> businessHours,
        List<LocalDate> holidays,
        int slotIntervalMin,
        int slotMaxOrders,
        int autoRejectMin,
        boolean orderingPaused) {

    public static AdminStoreSettingsResponse of(Store store, StoreSettings settings) {
        return new AdminStoreSettingsResponse(
                store.getName(), store.getPhone(), store.getAddress(), store.getAddressDetail(),
                store.getLatitude(), store.getLongitude(), store.getLocationNote(),
                settings.getBusinessHours(), settings.getHolidays(), settings.getSlotIntervalMin(),
                settings.getSlotMaxOrders(), settings.getAutoRejectMin(), settings.isOrderingPaused());
    }
}
