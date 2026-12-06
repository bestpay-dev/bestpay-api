package com.bestpay.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bestpay.global.error.BusinessException;
import com.bestpay.global.error.ErrorCode;
import com.bestpay.user.domain.UserRole;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class JwtProviderTest {

    static final String SECRET = "92qKTmf2IEg+Y5js7RuB6VZqXW3Kb8fWs7I1aRbAXatKiIOx62R54JaS1OkLyg3q";
    static final String OTHER_SECRET = "c2VjcmV0LWtleS1mb3ItdGVzdGluZy1vbmx5LTMyLWJ5dGVzLWxvbmc=";
    static final Instant NOW = Instant.parse("2026-10-17T06:00:00Z");

    JwtProvider provider(String secret, Instant now) {
        return new JwtProvider(
                new JwtProperties(secret, Duration.ofMinutes(30), Duration.ofDays(14)),
                Clock.fixed(now, ZoneId.of("Asia/Seoul")));
    }

    @Test
    void 발급한_토큰을_검증하면_회원_id와_권한이_나온다() {
        JwtProvider provider = provider(SECRET, NOW);
        String token = provider.createAccessToken(42L, UserRole.ADMIN);

        assertThat(provider.parse(token)).isEqualTo(new AuthUser(42L, UserRole.ADMIN));
        assertThat(provider.accessTokenValiditySeconds()).isEqualTo(1800);
    }

    @Test
    void 유효기간이_지나면_TOKEN_EXPIRED() {
        String token = provider(SECRET, NOW).createAccessToken(1L, UserRole.CUSTOMER);
        JwtProvider later = provider(SECRET, NOW.plus(Duration.ofMinutes(31)));

        assertThatThrownBy(() -> later.parse(token))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.TOKEN_EXPIRED);
    }

    @Test
    void 다른_키로_서명된_토큰은_INVALID_TOKEN() {
        String forged = provider(OTHER_SECRET, NOW).createAccessToken(1L, UserRole.SUPER_ADMIN);

        assertThatThrownBy(() -> provider(SECRET, NOW).parse(forged))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_TOKEN);
    }

    @Test
    void 형식이_잘못된_토큰은_INVALID_TOKEN() {
        assertThatThrownBy(() -> provider(SECRET, NOW).parse("not-a-jwt"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_TOKEN);
    }
}
