package com.bestpay.auth.kakao;

import com.bestpay.global.error.BusinessException;
import com.bestpay.global.error.ErrorCode;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Duration;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * 카카오 로그인 (REST API 방식).
 * 프론트가 카카오 인가 화면에서 받은 인가 코드를 넘기면, 토큰으로 교환한 뒤 회원 정보를 조회한다.
 * https://developers.kakao.com/docs/latest/ko/kakaologin/rest-api
 */
@Slf4j
@Component
public class KakaoOAuthClient {

    private final KakaoProperties properties;
    private final RestClient authClient;
    private final RestClient apiClient;

    public KakaoOAuthClient(KakaoProperties properties, RestClient.Builder builder) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(3));
        requestFactory.setReadTimeout(Duration.ofSeconds(5));

        this.properties = properties;
        this.authClient = builder.clone().requestFactory(requestFactory).baseUrl(properties.authBaseUrl()).build();
        this.apiClient = builder.clone().requestFactory(requestFactory).baseUrl(properties.apiBaseUrl()).build();
    }

    public KakaoUser fetchUser(String authorizationCode, String redirectUri) {
        String accessToken = requestAccessToken(authorizationCode, redirectUri);
        return requestUserInfo(accessToken);
    }

    private String requestAccessToken(String code, String redirectUri) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", properties.clientId());
        form.add("redirect_uri", redirectUri);
        form.add("code", code);
        if (properties.hasClientSecret()) {
            form.add("client_secret", properties.clientSecret());
        }

        TokenResponse response = call(() -> authClient.post()
                .uri("/oauth/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(TokenResponse.class));
        if (response == null || response.accessToken() == null) {
            throw new BusinessException(ErrorCode.KAKAO_LOGIN_FAILED);
        }
        return response.accessToken();
    }

    private KakaoUser requestUserInfo(String accessToken) {
        UserInfoResponse response = call(() -> apiClient.get()
                .uri("/v2/user/me")
                .headers(h -> h.setBearerAuth(accessToken))
                .retrieve()
                .body(UserInfoResponse.class));
        if (response == null || response.id() == null) {
            throw new BusinessException(ErrorCode.KAKAO_LOGIN_FAILED);
        }
        return new KakaoUser(String.valueOf(response.id()), response.nickname());
    }

    /** 4xx(잘못된/만료된 인가 코드 등)는 로그인 실패, 그 외(5xx·타임아웃)는 카카오 장애로 구분한다. */
    private <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (HttpClientErrorException e) {
            log.warn("Kakao login rejected: {} {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new BusinessException(ErrorCode.KAKAO_LOGIN_FAILED);
        } catch (RestClientException e) {
            log.error("Kakao API unavailable", e);
            throw new BusinessException(ErrorCode.KAKAO_UNAVAILABLE);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TokenResponse(@JsonProperty("access_token") String accessToken) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record UserInfoResponse(Long id, Properties properties, @JsonProperty("kakao_account") KakaoAccount kakaoAccount) {

        String nickname() {
            if (kakaoAccount != null && kakaoAccount.profile() != null && kakaoAccount.profile().nickname() != null) {
                return kakaoAccount.profile().nickname();
            }
            return properties != null ? properties.nickname() : null;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Properties(String nickname) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record KakaoAccount(Profile profile) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Profile(String nickname) {
    }
}
