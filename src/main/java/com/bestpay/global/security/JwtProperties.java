package com.bestpay.global.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param secret                 HS256 서명키 (Base64, 디코딩 후 32바이트 이상)
 * @param accessTokenValidity    액세스 토큰 유효기간
 * @param refreshTokenValidity   리프레시 토큰 유효기간
 */
@ConfigurationProperties(prefix = "bestpay.jwt")
public record JwtProperties(String secret, Duration accessTokenValidity, Duration refreshTokenValidity) {
}
