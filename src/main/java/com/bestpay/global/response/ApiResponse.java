package com.bestpay.global.response;

import com.bestpay.global.error.ErrorResponse;

/**
 * 모든 API의 공통 응답 형식.
 * <pre>
 * { "success": true,  "data": { ... }, "error": null }
 * { "success": false, "data": null,    "error": { "code": "...", "message": "..." } }
 * </pre>
 */
public record ApiResponse<T>(boolean success, T data, ErrorResponse error) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, data, null);
    }

    public static ApiResponse<Void> ok() {
        return new ApiResponse<>(true, null, null);
    }

    public static ApiResponse<Void> fail(ErrorResponse error) {
        return new ApiResponse<>(false, null, error);
    }
}
