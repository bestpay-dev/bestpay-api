package com.bestpay.payment.toss;

import com.bestpay.global.error.BusinessException;
import com.bestpay.global.error.ErrorCode;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * 토스페이먼츠 결제 승인. https://docs.tosspayments.com/reference
 * <p>응답을 못 받았거나 이미 처리됐다고 하면 결제를 조회해, 실제로 승인됐으면 성공으로 본다.
 */
@Slf4j
@Component
public class TossPaymentsClient {

    private static final Set<String> MAYBE_APPROVED = Set.of(
            "ALREADY_PROCESSED_PAYMENT", "ALREADY_COMPLETED_PAYMENT", "ALREADY_PROCESSING_REQUEST");

    private final TossProperties properties;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public TossPaymentsClient(TossProperties properties, RestClient.Builder builder, ObjectMapper objectMapper) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(3));
        requestFactory.setReadTimeout(Duration.ofSeconds(10));

        this.properties = properties;
        this.objectMapper = objectMapper;
        this.restClient = builder.clone()
                .requestFactory(requestFactory)
                .baseUrl(properties.baseUrl())
                .defaultHeaders(h -> h.setBasicAuth(String.valueOf(properties.secretKey()), ""))
                .build();
    }

    /**
     * @return 요청한 주문·금액으로 승인이 끝난 결제
     * @throws BusinessException 토스가 거절하면 PAYMENT_REJECTED, 그 밖의 실패는 PAYMENT_FAILED
     */
    public TossPayment confirm(String paymentKey, String orderId, int amount) {
        if (!properties.hasSecretKey()) {
            log.error("TOSS_SECRET_KEY is not set");
            throw new BusinessException(ErrorCode.PAYMENT_FAILED);
        }
        TossPayment payment;
        try {
            payment = parse(restClient.post()
                    .uri("/v1/payments/confirm")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("paymentKey", paymentKey, "orderId", orderId, "amount", amount))
                    .retrieve()
                    .body(String.class));
        } catch (HttpClientErrorException e) {
            JsonNode error = errorBody(e);
            String code = error.path("code").asString("");
            log.warn("Toss confirm rejected: orderId={} {} {}", orderId, e.getStatusCode(), code);
            if (MAYBE_APPROVED.contains(code)) {
                return findApproved(paymentKey, orderId, amount);
            }
            // 401은 우리 키 설정 문제라 손님에게 토스 문구를 보여주지 않는다.
            String message = error.path("message").asString("");
            if (e.getStatusCode().value() == 401 || message.isBlank()) {
                throw new BusinessException(ErrorCode.PAYMENT_FAILED);
            }
            throw new BusinessException(ErrorCode.PAYMENT_REJECTED, message);
        } catch (RestClientException e) {
            log.error("Toss confirm failed: orderId={}", orderId, e);
            return findApproved(paymentKey, orderId, amount);
        }
        return requireApproved(payment, orderId, amount);
    }

    private TossPayment findApproved(String paymentKey, String orderId, int amount) {
        try {
            return requireApproved(parse(restClient.get()
                    .uri("/v1/payments/{paymentKey}", paymentKey)
                    .retrieve()
                    .body(String.class)), orderId, amount);
        } catch (RestClientException e) {
            log.error("Toss lookup failed: orderId={}", orderId, e);
            throw new BusinessException(ErrorCode.PAYMENT_FAILED);
        }
    }

    private TossPayment requireApproved(TossPayment payment, String orderId, int amount) {
        if (!payment.approves(orderId, amount)) {
            log.error("Toss payment not approved as requested: orderId={} status={}", orderId, payment.status());
            throw new BusinessException(ErrorCode.PAYMENT_FAILED);
        }
        return payment;
    }

    private TossPayment parse(String body) {
        try {
            JsonNode node = objectMapper.readTree(body == null ? "{}" : body);
            String approvedAt = node.path("approvedAt").asString("");
            return new TossPayment(
                    node.path("paymentKey").asString(""),
                    node.path("orderId").asString(""),
                    node.path("status").asString(""),
                    node.path("method").asString(""),
                    node.path("totalAmount").asInt(0),
                    approvedAt.isEmpty() ? null : OffsetDateTime.parse(approvedAt),
                    body);
        } catch (JacksonException e) {
            log.error("Unreadable Toss response", e);
            throw new BusinessException(ErrorCode.PAYMENT_FAILED);
        }
    }

    private JsonNode errorBody(RestClientResponseException e) {
        try {
            return objectMapper.readTree(e.getResponseBodyAsString(java.nio.charset.StandardCharsets.UTF_8));
        } catch (JacksonException parseError) {
            return objectMapper.createObjectNode();
        }
    }
}
