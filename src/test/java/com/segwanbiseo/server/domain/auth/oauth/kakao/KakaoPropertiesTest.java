package com.segwanbiseo.server.domain.auth.oauth.kakao;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

public class KakaoPropertiesTest {

    @Test
    void 키와_시크릿과_콜백_주소가_모두_있으면_사용할_수_있다() {
        assertThat(properties("client-id", "client-secret").isConfigured()).isTrue();
    }

    @Test
    void 키나_시크릿이_비어_있으면_사용할_수_없다() {
        assertThat(properties("", "client-secret").isConfigured()).isFalse();
        assertThat(properties("client-id", " ").isConfigured()).isFalse();
        assertThat(properties(null, null).isConfigured()).isFalse();
    }

    @Test
    void 문자열로_출력해도_키와_시크릿이_드러나지_않는다() {
        assertThat(properties("client-id", "client-secret").toString())
            .doesNotContain("client-id", "client-secret");
    }

    private static KakaoProperties properties(String clientId, String clientSecret) {
        return new KakaoProperties(
            clientId,
            clientSecret,
            "http://localhost:8080/api/v1/auth/kakao/callback",
            "http://localhost:5173",
            "https://kauth.kakao.com",
            "https://kapi.kakao.com",
            Duration.ofSeconds(3),
            Duration.ofSeconds(5)
        );
    }

}
