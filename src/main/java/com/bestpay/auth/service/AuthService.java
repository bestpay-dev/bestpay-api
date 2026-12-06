package com.bestpay.auth.service;

import com.bestpay.auth.domain.SocialProvider;
import com.bestpay.auth.dto.LoginResponse;
import com.bestpay.auth.kakao.KakaoOAuthClient;
import com.bestpay.auth.kakao.KakaoProperties;
import com.bestpay.auth.kakao.KakaoUser;
import com.bestpay.global.error.BusinessException;
import com.bestpay.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * 로그인 흐름 조합. 카카오 API 호출 중에는 DB 트랜잭션(커넥션)을 잡지 않도록
 * 외부 호출과 DB 작업을 분리했다.
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final KakaoOAuthClient kakaoOAuthClient;
    private final KakaoProperties kakaoProperties;
    private final SocialUserService socialUserService;
    private final TokenService tokenService;

    public LoginResponse loginWithKakao(String code, String redirectUri) {
        if (kakaoProperties.allowedRedirectUris() == null || !kakaoProperties.allowedRedirectUris().contains(redirectUri)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "허용되지 않은 redirectUri 입니다.");
        }

        KakaoUser kakaoUser = kakaoOAuthClient.fetchUser(code, redirectUri);
        SocialUserService.Result result = findOrCreate(kakaoUser);
        if (!result.user().isActive()) {
            throw new BusinessException(ErrorCode.USER_WITHDRAWN);
        }

        TokenPair tokens = tokenService.issue(result.user());
        return LoginResponse.of(tokens, result.newUser(), result.user().isPhoneVerified());
    }

    public TokenPair refresh(String refreshToken) {
        return tokenService.rotate(refreshToken);
    }

    public void logout(String refreshToken) {
        tokenService.revoke(refreshToken);
    }

    /** 같은 카카오 계정으로 첫 로그인이 동시에 두 번 오면 한쪽은 UNIQUE 위반 → 다시 조회하면 이미 가입되어 있다. */
    private SocialUserService.Result findOrCreate(KakaoUser kakaoUser) {
        try {
            return socialUserService.findOrCreate(SocialProvider.KAKAO, kakaoUser.id(), kakaoUser.nickname());
        } catch (DataIntegrityViolationException e) {
            return socialUserService.findOrCreate(SocialProvider.KAKAO, kakaoUser.id(), kakaoUser.nickname());
        }
    }
}
