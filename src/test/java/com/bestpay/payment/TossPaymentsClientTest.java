package com.bestpay.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bestpay.global.error.BusinessException;
import com.bestpay.global.error.ErrorCode;
import com.bestpay.payment.toss.TossPayment;
import com.bestpay.payment.toss.TossPaymentsClient;
import com.bestpay.payment.toss.TossProperties;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/** 가짜 토스 서버(JDK HttpServer)를 띄워 실제 HTTP 요청·응답 해석까지 검증한다. */
class TossPaymentsClientTest {

    static final String PAID = """
            {"paymentKey":"pk_1","orderId":"BP20261017-0001","status":"DONE","method":"카드",
             "totalAmount":3200,"approvedAt":"2026-10-17T12:00:00+09:00","mId":"tvivarepublica"}
            """;

    HttpServer server;
    String baseUrl;
    AtomicReference<String> confirmBody = new AtomicReference<>();
    AtomicReference<String> authHeader = new AtomicReference<>();

    volatile int confirmStatus = 200;
    volatile String confirmResponse = PAID;
    volatile int lookupStatus = 200;
    volatile String lookupResponse = PAID;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/payments/confirm", exchange -> {
            authHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
            confirmBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, confirmStatus, confirmResponse);
        });
        server.createContext("/v1/payments/pk_1", exchange -> respond(exchange, lookupStatus, lookupResponse));
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void 시크릿_키로_인증해_승인을_요청하고_응답_원문을_남긴다() {
        TossPayment payment = confirm(client("test_sk_abc"));

        assertThat(authHeader.get())
                .isEqualTo("Basic " + Base64.getEncoder().encodeToString("test_sk_abc:".getBytes()));
        assertThat(confirmBody.get()).contains("\"paymentKey\":\"pk_1\"", "\"orderId\":\"BP20261017-0001\"",
                "\"amount\":3200");
        assertThat(payment.status()).isEqualTo("DONE");
        assertThat(payment.method()).isEqualTo("카드");
        assertThat(payment.totalAmount()).isEqualTo(3200);
        assertThat(payment.approvedAt()).isEqualTo(OffsetDateTime.parse("2026-10-17T12:00:00+09:00"));
        assertThat(payment.raw()).contains("tvivarepublica");
    }

    @Test
    void 카드_거절처럼_4xx면_토스의_안내_문구로_거절한다() {
        confirmStatus = 403;
        confirmResponse = "{\"code\":\"REJECT_CARD_PAYMENT\",\"message\":\"한도 초과 혹은 잔액부족으로 결제에 실패했습니다.\"}";

        assertFails(client("test_sk_abc"), ErrorCode.PAYMENT_REJECTED, "한도 초과 혹은 잔액부족으로 결제에 실패했습니다.");
    }

    @Test
    void 키가_잘못되면_손님_탓으로_돌리지_않는다() {
        confirmStatus = 401;
        confirmResponse = "{\"code\":\"UNAUTHORIZED_KEY\",\"message\":\"인증되지 않은 시크릿 키 혹은 클라이언트 키 입니다.\"}";

        assertFails(client("test_sk_abc"), ErrorCode.PAYMENT_FAILED, ErrorCode.PAYMENT_FAILED.getMessage());
    }

    @Test
    void 키가_없으면_요청하지_않는다() {
        assertFails(client(""), ErrorCode.PAYMENT_FAILED, ErrorCode.PAYMENT_FAILED.getMessage());
        assertThat(confirmBody.get()).isNull();
    }

    @Test
    void 이미_처리된_결제라고_하면_조회해서_승인된_결제를_돌려준다() {
        confirmStatus = 400;
        confirmResponse = "{\"code\":\"ALREADY_PROCESSED_PAYMENT\",\"message\":\"이미 처리된 결제 입니다.\"}";

        assertThat(confirm(client("test_sk_abc")).status()).isEqualTo("DONE");
    }

    @Test
    void 서버_오류가_나도_조회해_보니_승인됐으면_성공이다() {
        confirmStatus = 500;
        confirmResponse = "{\"code\":\"FAILED_INTERNAL_SYSTEM_PROCESSING\",\"message\":\"오류\"}";

        assertThat(confirm(client("test_sk_abc")).status()).isEqualTo("DONE");
    }

    @Test
    void 서버_오류이고_승인도_안_됐으면_실패다() {
        confirmStatus = 500;
        confirmResponse = "{}";
        lookupResponse = PAID.replace("DONE", "IN_PROGRESS");
        assertFails(client("test_sk_abc"), ErrorCode.PAYMENT_FAILED, ErrorCode.PAYMENT_FAILED.getMessage());

        lookupStatus = 500;
        assertFails(client("test_sk_abc"), ErrorCode.PAYMENT_FAILED, ErrorCode.PAYMENT_FAILED.getMessage());
    }

    @Test
    void 조회한_결제가_다른_주문이나_금액이면_성공으로_보지_않는다() {
        confirmStatus = 400;
        confirmResponse = "{\"code\":\"ALREADY_PROCESSED_PAYMENT\",\"message\":\"이미 처리된 결제 입니다.\"}";
        lookupResponse = PAID.replace("BP20261017-0001", "BP20261017-0002");
        assertFails(client("test_sk_abc"), ErrorCode.PAYMENT_FAILED, ErrorCode.PAYMENT_FAILED.getMessage());

        lookupResponse = PAID.replace("3200", "100");
        assertFails(client("test_sk_abc"), ErrorCode.PAYMENT_FAILED, ErrorCode.PAYMENT_FAILED.getMessage());
    }

    private TossPaymentsClient client(String secretKey) {
        return new TossPaymentsClient(new TossProperties(secretKey, baseUrl), RestClient.builder(),
                JsonMapper.builder().build());
    }

    private TossPayment confirm(TossPaymentsClient client) {
        return client.confirm("pk_1", "BP20261017-0001", 3200);
    }

    private void assertFails(TossPaymentsClient client, ErrorCode code, String message) {
        assertThatThrownBy(() -> confirm(client))
                .isInstanceOf(BusinessException.class)
                .hasMessage(message)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(code);
    }

    private static void respond(HttpExchange exchange, int status, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }
}
