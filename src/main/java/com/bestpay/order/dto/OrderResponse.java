package com.bestpay.order.dto;

import com.bestpay.order.domain.Order;
import com.bestpay.order.domain.OrderItem;
import com.bestpay.order.domain.OrderItemStatus;
import com.bestpay.order.domain.OrderStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * @param orderName   결제창에 보여줄 이름. 예: "볼펜 외 2건"
 * @param totalAmount 주문 금액. 결제 금액은 이 값과 같아야 한다.
 */
public record OrderResponse(
        String orderNo,
        String orderName,
        OrderStatus status,
        int totalAmount,
        int refundedAmount,
        LocalDate pickupDate,
        @JsonFormat(pattern = "HH:mm") LocalTime pickupTime,
        String pickupCode,
        String requestMemo,
        List<Item> items,
        LocalDateTime createdAt) {

    public record Item(
            Long id,
            Long optionId,
            String productName,
            String optionName,
            int unitPrice,
            int quantity,
            int amount,
            OrderItemStatus status) {

        private static Item from(OrderItem item) {
            return new Item(item.getId(), item.getOptionId(), item.getProductName(), item.getOptionName(),
                    item.getUnitPrice(), item.getQuantity(), item.amount(), item.getStatus());
        }
    }

    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getOrderNo(),
                order.name(),
                order.getStatus(),
                order.getTotalAmount(),
                order.getRefundedAmount(),
                order.getPickupSlot().getDate(),
                order.getPickupSlot().getStartTime(),
                order.getPickupCode(),
                order.getRequestMemo(),
                order.getItems().stream().map(Item::from).toList(),
                order.getCreatedAt());
    }
}
