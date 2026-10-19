package com.bestpay.global.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bestpay.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** local 프로필(기본값)에서 Swagger와 개발용 로그인이 동작하는지 확인한다. */
@IntegrationTest
class SwaggerLocalTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void OpenAPI_문서에_모든_API와_JWT_인증_스키마가_들어_있다() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("BestPay API"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.paths['/api/v1/auth/kakao']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/me']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/products']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/categories']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/dev/login']").exists())
                // 로그인한 사용자 주입용 파라미터(@AuthenticationPrincipal)가 입력란으로 노출되면 안 된다
                .andExpect(jsonPath("$.paths['/api/v1/me'].get.parameters").doesNotExist())
                // 로그인 없이 쓰는 API에는 자물쇠가 없고(빈 security), 내 정보 API는 전역 JWT 설정을 따른다
                .andExpect(jsonPath("$.paths['/api/v1/products'].get.security").isEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/me'].get.security").doesNotExist())
                .andExpect(jsonPath("$.security[0].bearerAuth").exists());
    }

    @Test
    void Swagger_UI_화면이_열린다() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    void 개발용_로그인으로_받은_토큰으로_내_정보를_조회한다() throws Exception {
        String login = mockMvc.perform(post("/api/v1/dev/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String accessToken = JsonPath.read(login, "$.data.accessToken");

        mockMvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("ADMIN"));

        // 같은 역할로 다시 로그인하면 같은 회원
        String again = mockMvc.perform(post("/api/v1/dev/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andReturn().getResponse().getContentAsString();
        String meBody = mockMvc.perform(get("/api/v1/me")
                        .header("Authorization", "Bearer " + JsonPath.read(again, "$.data.accessToken")))
                .andReturn().getResponse().getContentAsString();
        String firstMe = mockMvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + accessToken))
                .andReturn().getResponse().getContentAsString();
        assertThat((Object) JsonPath.read(meBody, "$.data.id")).isEqualTo(JsonPath.read(firstMe, "$.data.id"));
    }

    @Test
    void 개발용_로그인은_역할이_없으면_400() throws Exception {
        mockMvc.perform(post("/api/v1/dev/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    }
}
