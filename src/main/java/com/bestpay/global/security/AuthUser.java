package com.bestpay.global.security;

import com.bestpay.user.domain.UserRole;

/**
 * 인증된 사용자. 컨트롤러에서 {@code @AuthenticationPrincipal AuthUser authUser} 로 받는다.
 */
public record AuthUser(Long userId, UserRole role) {
}
