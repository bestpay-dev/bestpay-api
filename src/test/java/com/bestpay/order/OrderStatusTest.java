package com.bestpay.order;

import static com.bestpay.order.domain.OrderStatus.ACCEPTED;
import static com.bestpay.order.domain.OrderStatus.CANCELED;
import static com.bestpay.order.domain.OrderStatus.EXPIRED;
import static com.bestpay.order.domain.OrderStatus.NO_SHOW;
import static com.bestpay.order.domain.OrderStatus.PAID;
import static com.bestpay.order.domain.OrderStatus.PENDING_PAYMENT;
import static com.bestpay.order.domain.OrderStatus.PICKED_UP;
import static com.bestpay.order.domain.OrderStatus.READY;
import static com.bestpay.order.domain.OrderStatus.REJECTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bestpay.global.error.BusinessException;
import com.bestpay.global.error.ErrorCode;
import com.bestpay.order.domain.Order;
import com.bestpay.order.domain.OrderStatus;
import com.bestpay.order.domain.OrderStatusHistory;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** 주문 상태 전이 규칙 (설계 문서 4장) */
class OrderStatusTest {

    private final LocalDateTime now = LocalDateTime.of(2026, 10, 17, 12, 0);

    @Test
    void 설계한_전이만_허용한다() {
        Map<OrderStatus, Set<OrderStatus>> allowed = Map.of(
                PENDING_PAYMENT, Set.of(PAID, EXPIRED),
                PAID, Set.of(ACCEPTED, REJECTED, CANCELED),
                ACCEPTED, Set.of(READY),
                READY, Set.of(PICKED_UP, NO_SHOW));

        for (OrderStatus from : OrderStatus.values()) {
            for (OrderStatus to : OrderStatus.values()) {
                assertThat(from.canChangeTo(to))
                        .as("%s -> %s", from, to)
                        .isEqualTo(allowed.getOrDefault(from, Set.of()).contains(to));
            }
        }
    }

    @Test
    void 상태를_바꾸면_시각과_이력이_남는다() {
        Order order = newOrder();

        order.changeStatus(PAID, null, null, now.plusMinutes(1));
        order.changeStatus(ACCEPTED, 7L, null, now.plusMinutes(2));
        order.changeStatus(READY, 7L, null, now.plusMinutes(3));
        order.changeStatus(PICKED_UP, 7L, "코드 확인", now.plusMinutes(4));

        assertThat(order.getStatus()).isEqualTo(PICKED_UP);
        assertThat(order.getPaidAt()).isEqualTo(now.plusMinutes(1));
        assertThat(order.getAcceptedAt()).isEqualTo(now.plusMinutes(2));
        assertThat(order.getReadyAt()).isEqualTo(now.plusMinutes(3));
        assertThat(order.getPickedUpAt()).isEqualTo(now.plusMinutes(4));
        assertThat(order.getHistory())
                .extracting(OrderStatusHistory::getFromStatus, OrderStatusHistory::getToStatus)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(null, PENDING_PAYMENT),
                        org.assertj.core.groups.Tuple.tuple(PENDING_PAYMENT, PAID),
                        org.assertj.core.groups.Tuple.tuple(PAID, ACCEPTED),
                        org.assertj.core.groups.Tuple.tuple(ACCEPTED, READY),
                        org.assertj.core.groups.Tuple.tuple(READY, PICKED_UP));
    }

    @Test
    void 허용되지_않는_전이는_거절하고_아무것도_바꾸지_않는다() {
        Order order = newOrder();

        assertThatThrownBy(() -> order.changeStatus(PICKED_UP, 7L, null, now))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_ORDER_STATUS);
        assertThat(order.getStatus()).isEqualTo(PENDING_PAYMENT);
        assertThat(order.getPickedUpAt()).isNull();
        assertThat(order.getHistory()).hasSize(1);
    }

    private Order newOrder() {
        return Order.create("BP20261017-0001", 1L, 1L, null, "0042", null, now);
    }
}
