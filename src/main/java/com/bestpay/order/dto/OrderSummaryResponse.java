package com.bestpay.order.dto;

import com.bestpay.order.domain.Order;
import com.bestpay.order.domain.OrderStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record OrderSummaryResponse(
        String orderNo,
        String orderName,
        OrderStatus status,
        int totalAmount,
        LocalDate pickupDate,
        @JsonFormat(pattern = "HH:mm") LocalTime pickupTime,
        LocalDateTime createdAt) {

    public static OrderSummaryResponse from(Order order) {
        return new OrderSummaryResponse(
                order.getOrderNo(),
                order.name(),
                order.getStatus(),
                order.getTotalAmount(),
                order.getPickupSlot().getDate(),
                order.getPickupSlot().getStartTime(),
                order.getCreatedAt());
    }
}
