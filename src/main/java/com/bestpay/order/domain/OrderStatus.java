package com.bestpay.order.domain;

/** 주문 상태. 허용되는 전이는 여기에만 정의한다 (설계 문서 4장). */
public enum OrderStatus {
    /** 주문서를 만들고 결제를 기다리는 중 */
    PENDING_PAYMENT,
    /** 결제 완료, 사장님 수락 대기 */
    PAID,
    ACCEPTED,
    READY,
    PICKED_UP,
    /** 수락 전에 고객이 취소 */
    CANCELED,
    /** 사장님이 거절했거나 제때 수락하지 않음 */
    REJECTED,
    /** 제때 결제하지 않음 */
    EXPIRED,
    /** 영업 종료까지 찾아가지 않음 */
    NO_SHOW;

    public boolean canChangeTo(OrderStatus next) {
        return switch (this) {
            case PENDING_PAYMENT -> next == PAID || next == EXPIRED;
            case PAID -> next == ACCEPTED || next == REJECTED || next == CANCELED;
            case ACCEPTED -> next == READY;
            case READY -> next == PICKED_UP || next == NO_SHOW;
            case PICKED_UP, CANCELED, REJECTED, EXPIRED, NO_SHOW -> false;
        };
    }
}
