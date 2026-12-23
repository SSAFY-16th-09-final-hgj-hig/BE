package com.segwanbiseo.server.domain.auth.controller;

import com.segwanbiseo.server.domain.auth.exception.AuthErrorCode;
import com.segwanbiseo.server.domain.auth.oauth.OAuthStateCookieFactory;
import com.segwanbiseo.server.domain.auth.oauth.kakao.KakaoClient;
import com.segwanbiseo.server.domain.auth.oauth.kakao.KakaoLoginService;
import com.segwanbiseo.server.domain.auth.oauth.kakao.KakaoProperties;
import com.segwanbiseo.server.domain.auth.service.AuthTokens;
import com.segwanbiseo.server.global.exception.GeneralException;
import com.segwanbiseo.server.global.security.cookie.AuthCookieFactory;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@Slf4j
@Tag(name = "카카오 로그인 API", description = "브라우저 이동으로 호출 (fetch, Swagger 실행 불가)")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/auth/kakao")
public class KakaoAuthController {

    private static final String ERROR_CANCELLED = "kakao_cancelled";
    private static final String ERROR_WITHDRAWN = "withdrawn_member";
    private static final String ERROR_FAILED = "kakao_failed";

    private final KakaoProperties kakaoProperties;
    private final KakaoClient kakaoClient;
    private final KakaoLoginService kakaoLoginService;
    private final OAuthStateCookieFactory stateCookieFactory;
    private final AuthCookieFactory authCookieFactory;

    @Operation(summary = "카카오 로그인 시작 API", description = "카카오 로그인 화면으로 이동")
    @GetMapping("/login")
    public ResponseEntity<Void> login() {
        if (!kakaoProperties.isConfigured()) {
            log.warn("카카오 로그인 설정이 없어 시작할 수 없습니다.");

            return redirect(failureUri(ERROR_FAILED));
        }

        String state = stateCookieFactory.generateState();

        return redirect(kakaoClient.authorizeUri(state), stateCookieFactory.create(state).toString());
    }

    @Operation(summary = "카카오 로그인 콜백 API", description = "카카오가 호출하는 주소, 성공하면 토큰 쿠키를 발급하고 FE로 이동")
    @GetMapping("/callback")
    public ResponseEntity<Void> callback(
        @RequestParam(name = "code", required = false) String code,
        @RequestParam(name = "state", required = false) String state,
        @RequestParam(name = "error", required = false) String error,
        @Parameter(hidden = true)
        @CookieValue(name = OAuthStateCookieFactory.STATE_COOKIE, required = false)
        String cookieState
    ) {
        String expiredState = stateCookieFactory.expire().toString();  // 성공 실패와 관계없이 한 번만 사용

        if (!stateCookieFactory.matches(cookieState, state)) {  // 다른 값보다 먼저 검사
            log.warn("카카오 로그인 state 불일치");

            return redirect(failureUri(ERROR_FAILED), expiredState);
        }

        if (error != null || code == null) {
            return redirect(failureUri("access_denied".equals(error) ? ERROR_CANCELLED : ERROR_FAILED), expiredState);
        }

        try {
            AuthTokens tokens = kakaoLoginService.login(code);

            return redirect(
                URI.create(kakaoProperties.frontendUrl()),
                expiredState,
                authCookieFactory.createAccessTokenCookie(tokens.accessToken()).toString(),
                authCookieFactory.createRefreshTokenCookie(tokens.refreshToken()).toString()
            );
        }
        catch (GeneralException e) {
            boolean withdrawn = e.getErrorCode() == AuthErrorCode.WITHDRAWN_MEMBER;

            return redirect(failureUri(withdrawn ? ERROR_WITHDRAWN : ERROR_FAILED), expiredState);
        }
        catch (RuntimeException e) {  // 예상하지 못한 오류도 JSON 대신 로그인 화면으로
            log.error("카카오 로그인 처리 중 오류", e);

            return redirect(failureUri(ERROR_FAILED), expiredState);
        }
    }

    private URI failureUri(String error) {
        return URI.create(kakaoProperties.frontendUrl() + "/login?error=" + error);
    }

    private static ResponseEntity<Void> redirect(URI location, String... cookies) {
        ResponseEntity.BodyBuilder response = ResponseEntity.status(HttpStatus.FOUND).location(location);

        if (cookies.length > 0) {
            response.header(HttpHeaders.SET_COOKIE, cookies);
        }

        return response.build();
    }

}
