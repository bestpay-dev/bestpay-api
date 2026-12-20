package com.bestpay.order.domain;

import com.bestpay.global.common.BaseTimeEntity;
import com.bestpay.global.error.BusinessException;
import com.bestpay.global.error.ErrorCode;
import com.bestpay.pickup.domain.PickupSlot;
import com.bestpay.product.domain.ProductOption;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 주문. 상태는 {@link #changeStatus}로만 바꾸고, 바꿀 때마다 이력이 남는다. */
@Getter
@Entity
@Table(name = "orders")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Order extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 외부 노출용. 결제사의 orderId로도 쓴다. */
    @Column(name = "order_no", nullable = false, unique = true, length = 30)
    private String orderNo;

    @Column(name = "store_id", nullable = false)
    private Long storeId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pickup_slot_id")
    private PickupSlot pickupSlot;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "pickup_code", nullable = false, length = 4)
    private String pickupCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status;

    @Column(name = "total_amount", nullable = false)
    private int totalAmount;

    @Column(name = "refunded_amount", nullable = false)
    private int refundedAmount;

    @Column(name = "request_memo", length = 300)
    private String requestMemo;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "accepted_at")
    private LocalDateTime acceptedAt;

    @Column(name = "ready_at")
    private LocalDateTime readyAt;

    @Column(name = "picked_up_at")
    private LocalDateTime pickedUpAt;

    @OrderBy("id")
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    @OrderBy("id")
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    private List<OrderStatusHistory> history = new ArrayList<>();

    private Order(String orderNo, Long storeId, Long userId, PickupSlot pickupSlot, String pickupCode,
                  String requestMemo) {
        this.orderNo = orderNo;
        this.storeId = storeId;
        this.userId = userId;
        this.pickupSlot = pickupSlot;
        this.pickupCode = pickupCode;
        this.requestMemo = requestMemo;
        this.status = OrderStatus.PENDING_PAYMENT;
    }

    /** 결제를 기다리는 주문서. 품목은 {@link #addItem}으로 담는다. */
    public static Order create(String orderNo, Long storeId, Long userId, PickupSlot pickupSlot, String pickupCode,
                               String requestMemo, LocalDateTime now) {
        Order order = new Order(orderNo, storeId, userId, pickupSlot, pickupCode, requestMemo);
        order.history.add(new OrderStatusHistory(order, null, order.status, userId, null, now));
        return order;
    }

    /** 지금의 상품명·가격을 복사해 담고 합계에 더한다. */
    public void addItem(ProductOption option, int quantity) {
        OrderItem item = new OrderItem(this, option, quantity);
        items.add(item);
        totalAmount = Math.addExact(totalAmount, item.amount());
    }

    /**
     * @param changedBy 바꾼 사람. 시스템(스케줄러·웹훅)이면 null
     * @throws BusinessException 지금 상태에서 갈 수 없는 상태면 INVALID_ORDER_STATUS
     */
    public void changeStatus(OrderStatus next, Long changedBy, String reason, LocalDateTime now) {
        if (!status.canChangeTo(next)) {
            throw new BusinessException(ErrorCode.INVALID_ORDER_STATUS);
        }
        history.add(new OrderStatusHistory(this, status, next, changedBy, reason, now));
        status = next;
        switch (next) {
            case PAID -> paidAt = now;
            case ACCEPTED -> acceptedAt = now;
            case READY -> readyAt = now;
            case PICKED_UP -> pickedUpAt = now;
            default -> {
            }
        }
    }

    /** "볼펜" 또는 "볼펜 외 2건" */
    public String name() {
        String first = items.getFirst().getProductName();
        return items.size() == 1 ? first : first + " 외 " + (items.size() - 1) + "건";
    }
}
