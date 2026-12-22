package com.segwanbiseo.server.global.security.cookie;

import com.segwanbiseo.server.global.security.jwt.JwtProperties;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class AuthCookieFactoryTest {

    private static final Duration ACCESS_TOKEN_EXPIRATION = Duration.ofMinutes(30);
    private static final Duration REFRESH_TOKEN_EXPIRATION = Duration.ofDays(14);

    private final AuthCookieFactory authCookieFactory = createFactory(true);

    @Test
    void Access_쿠키는_모든_경로에_30분_동안_전송된다() {
        ResponseCookie cookie = authCookieFactory.createAccessTokenCookie("access-token");

        assertThat(cookie.getName()).isEqualTo("access_token");
        assertThat(cookie.getValue()).isEqualTo("access-token");
        assertThat(cookie.getPath()).isEqualTo("/");
        assertThat(cookie.getMaxAge()).isEqualTo(ACCESS_TOKEN_EXPIRATION);
        assertSecurityAttributes(cookie);
    }

    @Test
    void Refresh_쿠키는_인증_API_경로에만_14일_동안_전송된다() {
        ResponseCookie cookie = authCookieFactory.createRefreshTokenCookie("refresh-token");

        assertThat(cookie.getName()).isEqualTo("refresh_token");
        assertThat(cookie.getValue()).isEqualTo("refresh-token");
        assertThat(cookie.getPath()).isEqualTo("/api/v1/auth");
        assertThat(cookie.getMaxAge()).isEqualTo(REFRESH_TOKEN_EXPIRATION);
        assertSecurityAttributes(cookie);
    }

    @Test
    void 삭제_쿠키는_만들_때와_같은_이름과_경로로_즉시_만료된다() {
        assertExpired(authCookieFactory.expireAccessTokenCookie(), authCookieFactory.createAccessTokenCookie("access-token"));
        assertExpired(authCookieFactory.expireRefreshTokenCookie(), authCookieFactory.createRefreshTokenCookie("refresh-token"));
    }

    @Test
    void 로컬_설정이면_Secure_속성만_빠진다() {
        ResponseCookie cookie = createFactory(false).createAccessTokenCookie("access-token");

        assertThat(cookie.isSecure()).isFalse();
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getSameSite()).isEqualTo("Lax");
    }

    private static AuthCookieFactory createFactory(boolean secure) {
        return new AuthCookieFactory(
            new AuthCookieProperties(secure),
            new JwtProperties("unused", ACCESS_TOKEN_EXPIRATION, REFRESH_TOKEN_EXPIRATION)
        );
    }

    private void assertSecurityAttributes(ResponseCookie cookie) {
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.isSecure()).isTrue();
        assertThat(cookie.getSameSite()).isEqualTo("Lax");
    }

    private void assertExpired(ResponseCookie expired, ResponseCookie created) {
        assertThat(expired.getValue()).isEmpty();
        assertThat(expired.getMaxAge()).isEqualTo(Duration.ZERO);
        assertThat(expired.getName()).isEqualTo(created.getName());
        assertThat(expired.getPath()).isEqualTo(created.getPath());
    }

}
