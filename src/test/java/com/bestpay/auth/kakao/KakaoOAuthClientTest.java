package com.bestpay.auth.kakao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bestpay.global.error.BusinessException;
import com.bestpay.global.error.ErrorCode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

/**
 * 가짜 카카오 서버(JDK HttpServer)를 띄워 실제 HTTP 요청·JSON 파싱까지 검증한다.
 */
class KakaoOAuthClientTest {

    HttpServer server;
    KakaoOAuthClient client;
    AtomicReference<String> tokenRequestBody = new AtomicReference<>();
    AtomicReference<String> userInfoAuthHeader = new AtomicReference<>();

    volatile int tokenStatus = 200;
    volatile String userInfoJson = """
            {"id": 1234567890, "properties": {"nickname": "옛닉네임"},
             "kakao_account": {"profile": {"nickname": "문구왕"}, "email": "x@y.z"}}
            """;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/oauth/token", exchange -> {
            tokenRequestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            if (tokenStatus == 200) {
                respond(exchange, 200, "{\"access_token\":\"kakao-at\",\"token_type\":\"bearer\",\"expires_in\":21599}");
            } else {
                respond(exchange, tokenStatus, "{\"error\":\"invalid_grant\",\"error_code\":\"KOE320\"}");
            }
        });
        server.createContext("/v2/user/me", exchange -> {
            userInfoAuthHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
            respond(exchange, 200, userInfoJson);
        });
        server.start();

        String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        KakaoProperties properties = new KakaoProperties(
                "rest-api-key", "", List.of("http://localhost:3000/cb"), baseUrl, baseUrl);
        client = new KakaoOAuthClient(properties, RestClient.builder());
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void 인가코드를_토큰으로_교환하고_회원정보를_가져온다() {
        KakaoUser user = client.fetchUser("auth-code", "http://localhost:3000/cb");

        assertThat(user).isEqualTo(new KakaoUser("1234567890", "문구왕"));
        assertThat(tokenRequestBody.get())
                .contains("grant_type=authorization_code", "client_id=rest-api-key", "code=auth-code")
                .contains("redirect_uri=http%3A%2F%2Flocalhost%3A3000%2Fcb")
                .doesNotContain("client_secret");
        assertThat(userInfoAuthHeader.get()).isEqualTo("Bearer kakao-at");
    }

    @Test
    void 프로필_동의가_없으면_properties의_닉네임을_쓴다() {
        userInfoJson = "{\"id\": 1, \"properties\": {\"nickname\": \"옛닉네임\"}}";

        assertThat(client.fetchUser("c", "http://localhost:3000/cb").nickname()).isEqualTo("옛닉네임");
    }

    @Test
    void 카카오가_4xx를_주면_KAKAO_LOGIN_FAILED() {
        tokenStatus = 400;

        assertThatThrownBy(() -> client.fetchUser("expired-code", "http://localhost:3000/cb"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.KAKAO_LOGIN_FAILED);
    }

    @Test
    void 카카오가_5xx를_주면_KAKAO_UNAVAILABLE() {
        tokenStatus = 503;

        assertThatThrownBy(() -> client.fetchUser("c", "http://localhost:3000/cb"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.KAKAO_UNAVAILABLE);
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json;charset=UTF-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
