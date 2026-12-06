package com.bestpay.auth.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * @param code        카카오 인가 화면에서 redirectUri로 전달된 인가 코드
 * @param redirectUri 인가 요청 때 사용한 redirect_uri (토큰 교환 시 같은 값이어야 함)
 */
public record KakaoLoginRequest(@NotBlank String code, @NotBlank String redirectUri) {
}
