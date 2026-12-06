package com.bestpay.auth.dto;

import com.bestpay.auth.service.TokenPair;

/**
 * @param newUser       이번 로그인으로 가입된 회원인지
 * @param phoneVerified false면 프론트는 휴대폰 인증 화면으로 보낸다 (알림톡 발송에 필요)
 */
public record LoginResponse(
        String accessToken,
        long accessTokenExpiresIn,
        String refreshToken,
        long refreshTokenExpiresIn,
        boolean newUser,
        boolean phoneVerified) {

    public static LoginResponse of(TokenPair tokens, boolean newUser, boolean phoneVerified) {
        return new LoginResponse(
                tokens.accessToken(), tokens.accessTokenExpiresIn(),
                tokens.refreshToken(), tokens.refreshTokenExpiresIn(),
                newUser, phoneVerified);
    }
}
