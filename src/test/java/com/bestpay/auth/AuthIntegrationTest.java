package com.bestpay.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bestpay.auth.kakao.KakaoOAuthClient;
import com.bestpay.auth.kakao.KakaoUser;
import com.bestpay.global.error.BusinessException;
import com.bestpay.global.error.ErrorCode;
import com.bestpay.global.security.JwtProperties;
import com.bestpay.global.security.JwtProvider;
import com.bestpay.support.TestcontainersConfiguration;
import com.bestpay.user.domain.UserRole;
import com.jayway.jsonpath.JsonPath;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthIntegrationTest {

    static final String REDIRECT_URI = "http://localhost:3000/auth/kakao/callback";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtProperties jwtProperties;

    @MockitoBean
    KakaoOAuthClient kakaoOAuthClient;

    @Test
    void 첫_카카오_로그인은_가입되고_두번째는_같은_회원으로_로그인된다() throws Exception {
        givenKakaoUser("문구왕");

        String first = kakaoLogin().andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.newUser").value(true))
                .andExpect(jsonPath("$.data.phoneVerified").value(false))
                .andExpect(jsonPath("$.data.accessTokenExpiresIn").value(1800))
                .andReturn().getResponse().getContentAsString();

        String second = kakaoLogin().andExpect(status().isOk())
                .andExpect(jsonPath("$.data.newUser").value(false))
                .andReturn().getResponse().getContentAsString();

        Number firstUserId = meUserId(JsonPath.read(first, "$.data.accessToken"));
        Number secondUserId = meUserId(JsonPath.read(second, "$.data.accessToken"));
        assertThat(secondUserId).isEqualTo(firstUserId);
        verify(kakaoOAuthClient, times(2)).fetchUser("auth-code", REDIRECT_URI);
    }

    @Test
    void 내_정보는_액세스_토큰으로_조회한다() throws Exception {
        givenKakaoUser("홍길동");
        String accessToken = JsonPath.read(loginBody(), "$.data.accessToken");

        mockMvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("홍길동"))
                .andExpect(jsonPath("$.data.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.data.phoneVerified").value(false));
    }

    @Test
    void 토큰_없이_보호된_API를_호출하면_401_UNAUTHORIZED() throws Exception {
        mockMvc.perform(get("/api/v1/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    void 잘못된_토큰은_401_INVALID_TOKEN() throws Exception {
        mockMvc.perform(get("/api/v1/me").header("Authorization", "Bearer garbage"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_TOKEN"));
    }

    @Test
    void 만료된_토큰은_401_TOKEN_EXPIRED() throws Exception {
        JwtProvider pastProvider = new JwtProvider(jwtProperties,
                Clock.fixed(Instant.now().minus(Duration.ofHours(1)), ZoneId.of("Asia/Seoul")));
        String expired = pastProvider.createAccessToken(1L, UserRole.CUSTOMER);

        mockMvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("TOKEN_EXPIRED"));
    }

    @Test
    void 고객이_관리자_API를_호출하면_403_FORBIDDEN() throws Exception {
        givenKakaoUser("손님");
        String accessToken = JsonPath.read(loginBody(), "$.data.accessToken");

        mockMvc.perform(get("/api/v1/admin/orders").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void 리프레시_토큰으로_재발급하면_새_토큰이_나오고_기존_토큰은_쓸_수_없다() throws Exception {
        givenKakaoUser("재발급");
        String oldRefresh = JsonPath.read(loginBody(), "$.data.refreshToken");

        String refreshed = refresh(oldRefresh).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        String newRefresh = JsonPath.read(refreshed, "$.data.refreshToken");
        assertThat(newRefresh).isNotEqualTo(oldRefresh);

        // 폐기된 토큰 재사용 → 실패하고, 탈취 의심으로 새로 받은 토큰까지 모두 폐기된다
        refresh(oldRefresh).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_REFRESH_TOKEN"));
        refresh(newRefresh).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_REFRESH_TOKEN"));
    }

    @Test
    void 로그아웃하면_리프레시_토큰이_폐기된다() throws Exception {
        givenKakaoUser("로그아웃");
        String refreshToken = JsonPath.read(loginBody(), "$.data.refreshToken");

        mockMvc.perform(post("/api/v1/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                .andExpect(status().isOk());

        refresh(refreshToken).andExpect(status().isUnauthorized());
    }

    @Test
    void 없는_리프레시_토큰은_401() throws Exception {
        refresh("unknown-token").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_REFRESH_TOKEN"));
    }

    @Test
    void 허용되지_않은_redirectUri는_카카오를_호출하지_않고_400() throws Exception {
        mockMvc.perform(post("/api/v1/auth/kakao")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"auth-code\",\"redirectUri\":\"https://evil.example.com/cb\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
        verify(kakaoOAuthClient, never()).fetchUser(anyString(), anyString());
    }

    @Test
    void 카카오가_인가코드를_거부하면_400_KAKAO_LOGIN_FAILED() throws Exception {
        given(kakaoOAuthClient.fetchUser(anyString(), anyString()))
                .willThrow(new BusinessException(ErrorCode.KAKAO_LOGIN_FAILED));

        kakaoLogin().andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("KAKAO_LOGIN_FAILED"));
    }

    /** 테스트마다 새 카카오 계정으로 로그인되도록 랜덤 id 사용 */
    private void givenKakaoUser(String nickname) {
        given(kakaoOAuthClient.fetchUser(eq("auth-code"), eq(REDIRECT_URI)))
                .willReturn(new KakaoUser(UUID.randomUUID().toString(), nickname));
    }

    private ResultActions kakaoLogin() throws Exception {
        return mockMvc.perform(post("/api/v1/auth/kakao")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"auth-code\",\"redirectUri\":\"" + REDIRECT_URI + "\"}"));
    }

    private String loginBody() throws Exception {
        return kakaoLogin().andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refreshToken + "\"}"));
    }

    private Number meUserId(String accessToken) throws Exception {
        String body = mockMvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.data.id");
    }
}
