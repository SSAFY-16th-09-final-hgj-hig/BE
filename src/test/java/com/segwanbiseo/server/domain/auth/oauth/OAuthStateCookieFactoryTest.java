package com.segwanbiseo.server.domain.auth.oauth;

import com.segwanbiseo.server.global.security.cookie.AuthCookieProperties;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

public class OAuthStateCookieFactoryTest {

    private final OAuthStateCookieFactory factory = new OAuthStateCookieFactory(new AuthCookieProperties(true));

    @Test
    void state는_매번_다른_43자_문자열이다() {
        String first = factory.generateState();
        String second = factory.generateState();

        assertThat(first).hasSize(43).isNotEqualTo(second);  // 256비트를 Base64 URL로 표현하면 43자
    }

    @Test
    void state_쿠키는_카카오_경로에만_10분_동안_전송된다() {
        ResponseCookie cookie = factory.create("state-value");

        assertThat(cookie.getName()).isEqualTo("oauth_state");
        assertThat(cookie.getValue()).isEqualTo("state-value");
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.isSecure()).isTrue();
        assertThat(cookie.getSameSite()).isEqualTo("Lax");
        assertThat(cookie.getPath()).isEqualTo("/api/v1/auth/kakao");
        assertThat(cookie.getMaxAge()).isEqualTo(Duration.ofMinutes(10));
    }

    @Test
    void 만료_쿠키는_같은_경로에서_즉시_삭제된다() {
        ResponseCookie cookie = factory.expire();

        assertThat(cookie.getValue()).isEmpty();
        assertThat(cookie.getPath()).isEqualTo("/api/v1/auth/kakao");
        assertThat(cookie.getMaxAge()).isEqualTo(Duration.ZERO);
    }

    @Test
    void 쿠키와_요청의_state가_같을_때만_통과한다() {
        assertThat(factory.matches("state", "state")).isTrue();
        assertThat(factory.matches("state", "other")).isFalse();
        assertThat(factory.matches(null, "state")).isFalse();
        assertThat(factory.matches("state", null)).isFalse();
        assertThat(factory.matches("", "")).isFalse();  // 둘 다 비어 있어도 거부
    }

}
