package com.bestpay;

import static org.assertj.core.api.Assertions.assertThat;

import com.bestpay.auth.kakao.KakaoOAuthClient;
import com.bestpay.support.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * mock 없이 실제 빈 구성으로 앱이 뜨는지 확인한다. (다른 통합 테스트는 외부 연동을 mock으로 바꾼다)
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class BestPayApplicationTest {

    @Autowired
    KakaoOAuthClient kakaoOAuthClient;

    @Test
    void 애플리케이션이_실제_빈_구성으로_뜬다() {
        assertThat(kakaoOAuthClient).isNotNull();
    }
}
