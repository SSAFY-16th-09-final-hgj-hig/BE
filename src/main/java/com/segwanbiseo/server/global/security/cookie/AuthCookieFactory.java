package com.segwanbiseo.server.global.security.cookie;

import com.segwanbiseo.server.global.security.jwt.JwtProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@RequiredArgsConstructor
public class AuthCookieFactory {

    public static final String ACCESS_TOKEN_COOKIE = "access_token";
    public static final String REFRESH_TOKEN_COOKIE = "refresh_token";

    private static final String ACCESS_TOKEN_PATH = "/";
    private static final String REFRESH_TOKEN_PATH = "/api/v1/auth";  // 재발급, 로그아웃 요청에만 전송
    private static final String SAME_SITE = "Lax";  // 다른 사이트에서 시작된 POST, fetch 요청에는 전송하지 않기

    private final AuthCookieProperties cookieProperties;
    private final JwtProperties jwtProperties;

    public ResponseCookie createAccessTokenCookie(String token) {
        return createCookie(ACCESS_TOKEN_COOKIE, token, ACCESS_TOKEN_PATH, jwtProperties.accessTokenExpiration());
    }

    public ResponseCookie createRefreshTokenCookie(String token) {
        return createCookie(REFRESH_TOKEN_COOKIE, token, REFRESH_TOKEN_PATH, jwtProperties.refreshTokenExpiration());
    }

    public ResponseCookie expireAccessTokenCookie() {
        return createCookie(ACCESS_TOKEN_COOKIE, "", ACCESS_TOKEN_PATH, Duration.ZERO);
    }

    public ResponseCookie expireRefreshTokenCookie() {
        return createCookie(REFRESH_TOKEN_COOKIE, "", REFRESH_TOKEN_PATH, Duration.ZERO);
    }

    private ResponseCookie createCookie(String name, String value, String path, Duration maxAge) {
        return ResponseCookie.from(name, value)
            .httpOnly(true)                     // JavaScript에서 읽을 수 없음
            .secure(cookieProperties.secure())  // HTTPS에서만 전송
            .sameSite(SAME_SITE)
            .path(path)
            .maxAge(maxAge)                     // 0이면 브라우저가 즉시 삭제
            .build();
    }

}
