package com.bestpay.store.service;

import com.bestpay.global.error.BusinessException;
import com.bestpay.global.error.ErrorCode;
import com.bestpay.store.StoreProperties;
import com.bestpay.store.StoreSettingsChangedEvent;
import com.bestpay.store.domain.Store;
import com.bestpay.store.domain.StoreSettings;
import com.bestpay.store.dto.AdminStoreSettingsRequest;
import com.bestpay.store.dto.AdminStoreSettingsResponse;
import com.bestpay.store.dto.StoreResponse;
import com.bestpay.store.repository.StoreRepository;
import com.bestpay.store.repository.StoreSettingsRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 매장 정보와 운영 설정. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StoreService {

    private final StoreRepository storeRepository;
    private final StoreSettingsRepository storeSettingsRepository;
    private final StoreProperties storeProperties;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public StoreResponse getStore() {
        Store store = findStore();
        StoreSettings settings = findSettings();
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        return new StoreResponse(
                store.getName(), store.getPhone(), store.getAddress(), store.getAddressDetail(),
                store.getLatitude(), store.getLongitude(), store.getLocationNote(),
                settings.isOpenAt(now), settings.isOrderingPaused(), settings.hoursOn(today),
                settings.getBusinessHours(),
                settings.getHolidays().stream().filter(d -> !d.isBefore(today)).toList());
    }

    public AdminStoreSettingsResponse getSettings() {
        return AdminStoreSettingsResponse.of(findStore(), findSettings());
    }

    @Transactional
    public AdminStoreSettingsResponse updateSettings(AdminStoreSettingsRequest request) {
        Store store = findStore();
        StoreSettings settings = findSettings();
        store.update(request.name(), request.phone(), request.address(), request.addressDetail(),
                request.latitude(), request.longitude(), request.locationNote());
        settings.update(request.businessHours(), request.holidays(), request.slotIntervalMin(),
                request.slotMaxOrders(), request.autoRejectMin(), request.orderingPaused());
        events.publishEvent(new StoreSettingsChangedEvent());
        return AdminStoreSettingsResponse.of(store, settings);
    }

    private Store findStore() {
        return storeRepository.findById(storeProperties.id())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private StoreSettings findSettings() {
        return storeSettingsRepository.findById(storeProperties.id())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }
}
