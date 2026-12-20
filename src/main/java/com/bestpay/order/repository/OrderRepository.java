package com.bestpay.order.repository;

import com.bestpay.order.domain.Order;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<Order, Long> {

    @EntityGraph(attributePaths = "pickupSlot")
    Page<Order> findByUserId(Long userId, Pageable pageable);

    @EntityGraph(attributePaths = "pickupSlot")
    Optional<Order> findByOrderNoAndUserId(String orderNo, Long userId);

    /** 결제·취소처럼 상태를 바꾸기 전에 주문 행을 잠근다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.orderNo = :orderNo and o.userId = :userId")
    Optional<Order> findForUpdate(@Param("orderNo") String orderNo, @Param("userId") Long userId);

    /** 그날 번호를 1 늘린다. 행 잠금이 트랜잭션 끝까지 유지되어 번호가 겹치지 않는다. */
    @Modifying(flushAutomatically = true)
    @Query(value = """
            INSERT INTO order_sequences (store_id, order_date, last_no) VALUES (:storeId, :date, 1)
            ON DUPLICATE KEY UPDATE last_no = last_no + 1
            """, nativeQuery = true)
    void increaseSequence(@Param("storeId") Long storeId, @Param("date") LocalDate date);

    /** {@link #increaseSequence} 뒤에 같은 트랜잭션에서 호출한다. */
    @Query(value = "SELECT last_no FROM order_sequences WHERE store_id = :storeId AND order_date = :date",
            nativeQuery = true)
    int findSequence(@Param("storeId") Long storeId, @Param("date") LocalDate date);
}
