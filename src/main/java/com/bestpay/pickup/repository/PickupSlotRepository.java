package com.bestpay.pickup.repository;

import com.bestpay.pickup.domain.PickupSlot;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PickupSlotRepository extends JpaRepository<PickupSlot, Long> {

    List<PickupSlot> findAllByStoreIdAndDate(Long storeId, LocalDate date);

    Optional<PickupSlot> findByIdAndStoreId(Long id, Long storeId);

    /** 없으면 만들고, 있으면 정원만 맞춘다. 정원은 이미 받은 예약 수보다 작게 줄이지 않는다. */
    @Modifying(flushAutomatically = true)
    @Query(value = """
            INSERT INTO pickup_slots (store_id, slot_date, start_time, max_orders, reserved_count, created_at, updated_at)
            VALUES (:storeId, :date, :time, :maxOrders, 0, :now, :now)
            ON DUPLICATE KEY UPDATE max_orders = GREATEST(:maxOrders, reserved_count), updated_at = :now
            """, nativeQuery = true)
    void upsert(@Param("storeId") Long storeId, @Param("date") LocalDate date, @Param("time") LocalTime time,
                @Param("maxOrders") int maxOrders, @Param("now") LocalDateTime now);

    /** 자리가 있을 때만 1 늘린다. 반환값이 0이면 마감 */
    @Modifying(flushAutomatically = true)
    @Query("update PickupSlot s set s.reservedCount = s.reservedCount + 1, s.updatedAt = :now "
            + "where s.id = :id and s.reservedCount < s.maxOrders and s.reservedCount < :limit")
    int reserve(@Param("id") Long id, @Param("limit") int limit, @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true)
    @Query("update PickupSlot s set s.reservedCount = s.reservedCount - 1, s.updatedAt = :now "
            + "where s.id = :id and s.reservedCount > 0")
    int release(@Param("id") Long id, @Param("now") LocalDateTime now);
}
