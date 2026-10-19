package com.bestpay.global.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger UI 상단 Authorize 버튼에 액세스 토큰(JWT)을 넣으면 모든 요청에 Authorization 헤더가 붙는다.
 * (springdoc 자체가 꺼진 환경에서는 이 빈이 쓰이지 않는다)
 */
@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearerAuth";

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("BestPay API")
                        .description("""
                                문구점 단일 매장 온라인 주문·픽업 서비스 API.

                                모든 응답은 `{ success, data, error }` 형식입니다.
                                로그인이 필요한 API는 우측 상단 **Authorize** 에 액세스 토큰을 넣고 호출하세요.
                                로컬에서는 `POST /api/v1/dev/login` 으로 토큰을 바로 받을 수 있습니다.""")
                        .version("v1"))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }
}
