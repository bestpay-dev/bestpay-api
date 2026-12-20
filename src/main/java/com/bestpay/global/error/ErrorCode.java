package com.bestpay.global.error;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * 에러 코드 목록. 프론트는 code 값으로 분기하고, message는 그대로 사용자에게 보여줄 수 있다.
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // 공통
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "권한이 없습니다."),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 리소스를 찾을 수 없습니다."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 요청 방식입니다."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "일시적인 오류가 발생했습니다. 잠시 후 다시 시도해 주세요."),

    // 인증
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "유효하지 않은 인증 정보입니다. 다시 로그인해 주세요."),
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "로그인이 만료되었습니다."),   // 프론트는 이 코드를 받으면 /auth/refresh 호출
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "로그인 정보가 만료되었습니다. 다시 로그인해 주세요."),
    KAKAO_LOGIN_FAILED(HttpStatus.BAD_REQUEST, "카카오 로그인에 실패했습니다. 다시 시도해 주세요."),
    KAKAO_UNAVAILABLE(HttpStatus.BAD_GATEWAY, "카카오 서버와 통신할 수 없습니다. 잠시 후 다시 시도해 주세요."),

    // 회원
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "회원 정보를 찾을 수 없습니다."),
    USER_WITHDRAWN(HttpStatus.FORBIDDEN, "탈퇴한 회원입니다."),

    // 상품 / 재고
    CATEGORY_NOT_FOUND(HttpStatus.NOT_FOUND, "카테고리를 찾을 수 없습니다."),
    DUPLICATE_CATEGORY(HttpStatus.CONFLICT, "같은 위치에 같은 이름의 카테고리가 이미 있습니다."),
    INVALID_CATEGORY_PARENT(HttpStatus.BAD_REQUEST, "카테고리는 2단계까지만 만들 수 있습니다."),
    CATEGORY_NOT_EMPTY(HttpStatus.CONFLICT, "하위 카테고리나 상품이 있는 카테고리는 삭제할 수 없습니다. 숨김 처리해 주세요."),
    PRODUCT_NOT_FOUND(HttpStatus.NOT_FOUND, "상품을 찾을 수 없습니다."),
    PRODUCT_IN_USE(HttpStatus.CONFLICT, "주문이나 장바구니에 담긴 적 있는 상품은 삭제할 수 없습니다. 숨김 처리해 주세요."),
    OPTION_NOT_FOUND(HttpStatus.NOT_FOUND, "옵션을 찾을 수 없습니다."),
    OPTION_IN_USE(HttpStatus.CONFLICT, "주문이나 장바구니에 담긴 적 있는 옵션은 삭제할 수 없습니다."),
    DUPLICATE_BARCODE(HttpStatus.CONFLICT, "이미 등록된 바코드입니다."),
    CONCURRENT_MODIFICATION(HttpStatus.CONFLICT, "다른 곳에서 먼저 수정되었습니다. 새로고침한 뒤 다시 시도해 주세요."),
    OUT_OF_STOCK(HttpStatus.CONFLICT, "재고가 부족합니다."),

    // 장바구니
    CART_ITEM_NOT_FOUND(HttpStatus.NOT_FOUND, "장바구니에 없는 상품입니다."),
    CART_QUANTITY_EXCEEDED(HttpStatus.BAD_REQUEST, "한 상품은 99개까지 담을 수 있습니다."),

    // 주문 / 픽업
    ORDER_NOT_FOUND(HttpStatus.NOT_FOUND, "주문을 찾을 수 없습니다."),
    INVALID_ORDER_STATUS(HttpStatus.CONFLICT, "현재 주문 상태에서는 처리할 수 없습니다."),
    ORDER_ALREADY_ACCEPTED(HttpStatus.CONFLICT, "이미 수락된 주문입니다."),
    PICKUP_SLOT_UNAVAILABLE(HttpStatus.CONFLICT, "선택할 수 없는 픽업 시간입니다. 다시 골라 주세요."),
    PICKUP_SLOT_FULL(HttpStatus.CONFLICT, "선택한 픽업 시간이 마감되었습니다."),
    ORDERING_PAUSED(HttpStatus.SERVICE_UNAVAILABLE, "지금은 주문을 받지 않고 있습니다."),

    // 결제
    PAYMENT_AMOUNT_MISMATCH(HttpStatus.BAD_REQUEST, "결제 금액이 주문 금액과 다릅니다."),
    PAYMENT_REJECTED(HttpStatus.BAD_REQUEST, "결제가 승인되지 않았습니다."),
    PAYMENT_FAILED(HttpStatus.BAD_GATEWAY, "결제 처리에 실패했습니다.");

    private final HttpStatus status;
    private final String message;
}
