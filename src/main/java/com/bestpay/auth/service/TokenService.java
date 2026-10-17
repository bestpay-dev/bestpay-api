package com.bestpay.auth.service;

import com.bestpay.auth.domain.RefreshToken;
import com.bestpay.auth.repository.RefreshTokenRepository;
import com.bestpay.global.error.BusinessException;
import com.bestpay.global.error.ErrorCode;
import com.bestpay.global.security.JwtProperties;
import com.bestpay.global.security.JwtProvider;
import com.bestpay.user.domain.User;
import com.bestpay.user.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 액세스/리프레시 토큰 발급, 재발급(rotation), 폐기.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final JwtProvider jwtProvider;
    private final JwtProperties jwtProperties;
    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    @Transactional
    public TokenPair issue(User user) {
        String refreshToken = generateRefreshToken();
        LocalDateTime expiresAt = LocalDateTime.now(clock).plus(jwtProperties.refreshTokenValidity());
        refreshTokenRepository.save(new RefreshToken(user.getId(), hash(refreshToken), expiresAt));

        return new TokenPair(
                jwtProvider.createAccessToken(user.getId(), user.getRole()),
                jwtProvider.accessTokenValiditySeconds(),
                refreshToken,
                jwtProperties.refreshTokenValidity().toSeconds());
    }

    /**
     * 리프레시 토큰으로 새 토큰 쌍을 발급하고 기존 토큰은 폐기한다.
     * 이미 폐기된 토큰이 다시 들어오면 탈취된 것으로 보고 그 회원의 모든 토큰을 폐기한다.
     * (이 폐기는 예외가 나도 커밋되어야 하므로 noRollbackFor)
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public TokenPair rotate(String refreshToken) {
        LocalDateTime now = LocalDateTime.now(clock);
        RefreshToken saved = refreshTokenRepository.findByTokenHash(hash(refreshToken))
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN));

        if (saved.isRevoked()) {
            log.warn("Revoked refresh token reused. userId={}", saved.getUserId());
            refreshTokenRepository.revokeAllByUserId(saved.getUserId(), now);
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        if (saved.isExpired(now)) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        User user = userRepository.findById(saved.getUserId())
                .filter(User::isActive)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN));

        saved.revoke(now);
        return issue(user);
    }

    /** 로그아웃. 없는 토큰이어도 성공으로 처리한다. */
    @Transactional
    public void revoke(String refreshToken) {
        refreshTokenRepository.findByTokenHash(hash(refreshToken))
                .ifPresent(token -> token.revoke(LocalDateTime.now(clock)));
    }

    private static String generateRefreshToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
