package com.bestpay.pickup.domain;

import com.bestpay.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 픽업 시간대. 생성과 예약 수 변경은 동시 요청에 안전하도록 {@code PickupSlotRepository}의 쿼리로만 한다.
 */
@Getter
@Entity
@Table(name = "pickup_slots")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PickupSlot extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "store_id", nullable = false)
    private Long storeId;

    @Column(name = "slot_date", nullable = false)
    private LocalDate date;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "max_orders", nullable = false)
    private int maxOrders;

    @Column(name = "reserved_count", nullable = false)
    private int reservedCount;

    /** @param limit 지금 설정의 슬롯당 최대 주문 수. 설정을 줄인 뒤에는 저장된 값보다 작을 수 있다. */
    public boolean hasRoom(int limit) {
        return reservedCount < Math.min(maxOrders, limit);
    }
}
