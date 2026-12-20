package com.bestpay.payment.toss;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param secretKey 토스페이먼츠 시크릿 키 (test_sk_..). 저장소에 넣지 않고 환경변수로 받는다.
 */
@ConfigurationProperties(prefix = "bestpay.toss")
public record TossProperties(String secretKey, @DefaultValue("https://api.tosspayments.com") String baseUrl) {

    public boolean hasSecretKey() {
        return secretKey != null && !secretKey.isBlank();
    }
}
