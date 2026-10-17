package com.bestpay.global.error;

import lombok.Getter;

/**
 * 서비스 로직에서 의도적으로 던지는 예외. GlobalExceptionHandler가 ErrorCode의 상태코드로 응답한다.
 * <pre>
 * throw new BusinessException(ErrorCode.ORDER_NOT_FOUND);
 * </pre>
 */
@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    /** 기본 메시지 대신 상황에 맞는 메시지를 보여줄 때 사용 (예: "'모나미 153' 재고가 부족합니다.") */
    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }
}
