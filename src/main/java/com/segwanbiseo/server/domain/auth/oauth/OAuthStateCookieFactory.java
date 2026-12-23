package com.segwanbiseo.server.domain.auth.oauth;

import com.segwanbiseo.server.global.security.cookie.AuthCookieProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;

@Component
@RequiredArgsConstructor
public class OAuthStateCookieFactory {

    public static final String STATE_COOKIE = "oauth_state";

    private static final int STATE_BYTES = 32;
    private static final String STATE_PATH = "/api/v1/auth/kakao";  // 카카오 로그인 요청에만 전송
    private static final String SAME_SITE = "Lax";  // 카카오에서 돌아오는 페이지 이동에는 전송되어야 함 (Strict 사용 불가)
    private static final Duration STATE_MAX_AGE = Duration.ofMinutes(10);  // 카카오 화면에서 로그인할 시간

    private final SecureRandom secureRandom = new SecureRandom();
    private final AuthCookieProperties cookieProperties;

    public String generateState() {  // 추측 불가능한 일회용 값
        byte[] bytes = new byte[STATE_BYTES];
        secureRandom.nextBytes(bytes);

        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public ResponseCookie create(String state) {
        return createCookie(state, STATE_MAX_AGE);
    }

    public ResponseCookie expire() {
        return createCookie("", Duration.ZERO);
    }

    public boolean matches(String cookieState, String requestState) {  // 로그인을 시작한 브라우저가 맞는지 확인
        if (cookieState == null || cookieState.isBlank() || requestState == null) {
            return false;
        }

        // 비교 시간으로 값을 추측할 수 없게 비교
        return MessageDigest.isEqual(cookieState.getBytes(StandardCharsets.UTF_8), requestState.getBytes(StandardCharsets.UTF_8));
    }

    private ResponseCookie createCookie(String value, Duration maxAge) {
        return ResponseCookie.from(STATE_COOKIE, value)
            .httpOnly(true)
            .secure(cookieProperties.secure())
            .sameSite(SAME_SITE)
            .path(STATE_PATH)
            .maxAge(maxAge)
            .build();
    }

}
