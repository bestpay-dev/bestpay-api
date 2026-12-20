package com.bestpay.payment.toss;

import java.time.OffsetDateTime;

/** 토스의 Payment 객체 중 쓰는 값. raw는 응답 원문 */
public record TossPayment(String paymentKey, String orderId, String status, String method, int totalAmount,
                          OffsetDateTime approvedAt, String raw) {

    /** 요청한 주문·금액 그대로 승인된 결제인지 */
    public boolean approves(String orderId, int amount) {
        return "DONE".equals(status) && orderId.equals(this.orderId) && totalAmount == amount;
    }
}
