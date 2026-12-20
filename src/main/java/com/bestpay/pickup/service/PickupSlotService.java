package com.bestpay.pickup.service;

import com.bestpay.global.error.BusinessException;
import com.bestpay.global.error.ErrorCode;
import com.bestpay.pickup.domain.PickupSlot;
import com.bestpay.pickup.domain.SlotTimes;
import com.bestpay.pickup.dto.PickupSlotsResponse;
import com.bestpay.pickup.repository.PickupSlotRepository;
import com.bestpay.store.StoreProperties;
import com.bestpay.store.StoreSettingsChangedEvent;
import com.bestpay.store.domain.StoreSettings;
import com.bestpay.store.repository.StoreSettingsRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 픽업 슬롯. 설정이 바뀌어도 예약이 걸린 슬롯을 지우지 않고, 지금 설정에 없는 시간은 조회·예약에서 뺀다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PickupSlotService {

    /** 오늘을 포함해 며칠 치를 열어 둘지 */
    static final int DAYS_AHEAD = 7;

    private final PickupSlotRepository pickupSlotRepository;
    private final StoreSettingsRepository storeSettingsRepository;
    private final StoreProperties storeProperties;
    private final Clock clock;

    /** 매일 00:05, 서버 시작, 설정 저장 때. 여러 번 실행해도 결과가 같다. */
    @Scheduled(cron = "0 5 0 * * *")
    @EventListener({ApplicationReadyEvent.class, StoreSettingsChangedEvent.class})
    @Transactional
    public void generateUpcoming() {
        StoreSettings settings = findSettings();
        LocalDateTime now = LocalDateTime.now(clock);
        for (int i = 0; i < DAYS_AHEAD; i++) {
            LocalDate date = now.toLocalDate().plusDays(i);
            for (LocalTime time : SlotTimes.of(settings.hoursOn(date), settings.getSlotIntervalMin())) {
                pickupSlotRepository.upsert(storeProperties.id(), date, time, settings.getSlotMaxOrders(), now);
            }
        }
    }

    /** @param date null이면 오늘 */
    public PickupSlotsResponse getSlots(LocalDate date) {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        LocalDate target = date == null ? today : date;
        if (target.isBefore(today) || !target.isBefore(today.plusDays(DAYS_AHEAD))) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "오늘부터 " + DAYS_AHEAD + "일 안의 날짜를 선택해 주세요.");
        }

        StoreSettings settings = findSettings();
        Set<LocalTime> offered = offeredTimes(settings, target);
        List<PickupSlotsResponse.Slot> slots = pickupSlotRepository
                .findAllByStoreIdAndDate(storeProperties.id(), target).stream()
                .filter(s -> offered.contains(s.getStartTime()) && isUpcoming(s, now))
                // DB의 TIME은 jdbc.time_zone으로 변환되어, 서버 시간대가 다르면 DB 정렬 순서가 어긋난다.
                .sorted(Comparator.comparing(PickupSlot::getStartTime))
                .map(s -> new PickupSlotsResponse.Slot(s.getId(), s.getStartTime(),
                        !settings.isOrderingPaused() && s.hasRoom(settings.getSlotMaxOrders())))
                .toList();
        return new PickupSlotsResponse(target, settings.isOrderingPaused(), slots);
    }

    /** 주문 생성에서 자리를 잡는다. 주문 트랜잭션에 함께 묶인다. */
    @Transactional
    public void reserve(Long slotId) {
        LocalDateTime now = LocalDateTime.now(clock);
        StoreSettings settings = findSettings();
        pickupSlotRepository.findByIdAndStoreId(slotId, storeProperties.id())
                .filter(s -> isUpcoming(s, now) && offeredTimes(settings, s.getDate()).contains(s.getStartTime()))
                .orElseThrow(() -> new BusinessException(ErrorCode.PICKUP_SLOT_UNAVAILABLE));
        if (pickupSlotRepository.reserve(slotId, settings.getSlotMaxOrders(), now) == 0) {
            throw new BusinessException(ErrorCode.PICKUP_SLOT_FULL);
        }
    }

    /** 취소·만료된 주문의 자리를 돌려준다. */
    @Transactional
    public void release(Long slotId) {
        pickupSlotRepository.release(slotId, LocalDateTime.now(clock));
    }

    private Set<LocalTime> offeredTimes(StoreSettings settings, LocalDate date) {
        return SlotTimes.of(settings.hoursOn(date), settings.getSlotIntervalMin()).stream().collect(Collectors.toSet());
    }

    private boolean isUpcoming(PickupSlot slot, LocalDateTime now) {
        return LocalDateTime.of(slot.getDate(), slot.getStartTime()).isAfter(now);
    }

    private StoreSettings findSettings() {
        return storeSettingsRepository.findById(storeProperties.id())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }
}
