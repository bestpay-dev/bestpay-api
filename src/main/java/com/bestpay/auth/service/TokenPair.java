package com.bestpay.auth.service;

public record TokenPair(
        String accessToken,
        long accessTokenExpiresIn,
        String refreshToken,
        long refreshTokenExpiresIn) {
}
