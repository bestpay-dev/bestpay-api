package com.bestpay.global.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bestpay.auth.dev.DevAuthController;
import com.bestpay.support.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * local이 아닌 프로필(운영 등)에서는 Swagger 문서와 개발용 로그인이 존재하지 않아야 한다.
 * 운영 설정(DB_URL 등)을 흉내 낼 수 없으므로 임의의 "staging" 프로필에 필요한 값만 직접 준다.
 */
@SpringBootTest(properties = {
        "spring.flyway.locations=classpath:db/migration",
        "bestpay.jwt.secret=92qKTmf2IEg+Y5js7RuB6VZqXW3Kb8fWs7I1aRbAXatKiIOx62R54JaS1OkLyg3q"
})
@ActiveProfiles("staging")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SwaggerDisabledOutsideLocalTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ApplicationContext context;

    @Test
    void OpenAPI_문서와_Swagger_UI는_404() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isNotFound());
    }

    @Test
    void 개발용_로그인_빈과_엔드포인트가_없다() throws Exception {
        assertThat(context.getBeanNamesForType(DevAuthController.class)).isEmpty();
        mockMvc.perform(post("/api/v1/dev/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isNotFound());
    }
}
