package com.bestpay.auth.dev;

import com.bestpay.auth.domain.SocialAccount;
import com.bestpay.auth.domain.SocialProvider;
import com.bestpay.auth.repository.SocialAccountRepository;
import com.bestpay.auth.service.TokenPair;
import com.bestpay.auth.service.TokenService;
import com.bestpay.user.domain.User;
import com.bestpay.user.domain.UserRole;
import com.bestpay.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 로컬 개발 전용 로그인. 카카오 키 없이 Swagger에서 인증이 필요한 API를 시험하기 위한 것이다.
 * local 프로필에서만 빈으로 등록되므로 운영 등 다른 환경에는 존재하지 않는다.
 */
@Service
@Profile("local")
@RequiredArgsConstructor
public class DevAuthService {

    private final SocialAccountRepository socialAccountRepository;
    private final UserRepository userRepository;
    private final TokenService tokenService;

    /** 역할별 개발용 회원(`dev-customer`, `dev-admin`)을 만들거나 찾아 토큰을 발급한다. */
    @Transactional
    public TokenPair login(UserRole role) {
        String providerUserId = "dev-" + role.name().toLowerCase();
        User user = socialAccountRepository.findByProviderAndProviderUserId(SocialProvider.KAKAO, providerUserId)
                .map(SocialAccount::getUser)
                .orElseGet(() -> {
                    User created = userRepository.save(User.create("개발용 " + role.name(), role));
                    socialAccountRepository.save(new SocialAccount(created, SocialProvider.KAKAO, providerUserId));
                    return created;
                });
        return tokenService.issue(user);
    }
}
