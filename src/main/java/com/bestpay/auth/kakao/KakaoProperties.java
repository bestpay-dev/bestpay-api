package com.bestpay.auth.kakao;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param clientId            카카오 developers > 앱 키 > REST API 키
 * @param clientSecret        보안 > Client Secret (사용 설정한 경우에만, 아니면 빈 값)
 * @param allowedRedirectUris 프론트가 보낼 수 있는 redirect_uri 목록. 카카오 콘솔에 등록한 값과 같아야 한다.
 */
@ConfigurationProperties(prefix = "bestpay.kakao")
public record KakaoProperties(
        String clientId,
        String clientSecret,
        List<String> allowedRedirectUris,
        @DefaultValue("https://kauth.kakao.com") String authBaseUrl,
        @DefaultValue("https://kapi.kakao.com") String apiBaseUrl) {

    public boolean hasClientSecret() {
        return clientSecret != null && !clientSecret.isBlank();
    }
}
