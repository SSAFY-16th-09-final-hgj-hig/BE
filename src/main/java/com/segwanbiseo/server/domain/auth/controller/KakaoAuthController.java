package com.segwanbiseo.server.domain.auth.controller;

import com.segwanbiseo.server.domain.auth.exception.AuthErrorCode;
import com.segwanbiseo.server.domain.auth.oauth.OAuthStateCookieFactory;
import com.segwanbiseo.server.domain.auth.oauth.kakao.KakaoClient;
import com.segwanbiseo.server.domain.auth.oauth.kakao.KakaoLoginService;
import com.segwanbiseo.server.domain.auth.oauth.kakao.KakaoProperties;
import com.segwanbiseo.server.domain.auth.service.AuthTokens;
import com.segwanbiseo.server.global.exception.BaseErrorCode;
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
import java.util.function.Function;

@Slf4j
@Tag(name = "카카오 로그인 API", description = "브라우저 이동으로 호출 (fetch, Swagger 실행 불가)")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/auth/kakao")
public class KakaoAuthController {

    private static final String ERROR_CANCELLED = "kakao_cancelled";
    private static final String ERROR_WITHDRAWN = "withdrawn_member";
    private static final String ERROR_CANCEL_EXPIRED = "withdrawal_cancel_expired";
    private static final String ERROR_NOT_WITHDRAWN = "not_withdrawn_member";
    private static final String ERROR_FAILED = "kakao_failed";
    private static final String CANCEL_STATE_PREFIX = "cancel.";  // 콜백에서 로그인과 탈퇴 철회를 구분

    private final KakaoProperties kakaoProperties;
    private final KakaoClient kakaoClient;
    private final KakaoLoginService kakaoLoginService;
    private final OAuthStateCookieFactory stateCookieFactory;
    private final AuthCookieFactory authCookieFactory;

    @Operation(summary = "카카오 로그인 시작 API", description = "카카오 로그인 화면으로 이동")
    @GetMapping("/login")
    public ResponseEntity<Void> login() {
        return start("", kakaoClient::authorizeUri);
    }

    @Operation(summary = "카카오 회원 탈퇴 철회 시작 API", description = "카카오 로그인으로 본인을 확인하고 30일 안이면 계정을 복구한 뒤 로그인 처리")
    @GetMapping("/withdrawal/cancel")
    public ResponseEntity<Void> cancelWithdrawal() {
        return start(CANCEL_STATE_PREFIX, kakaoClient::reauthenticateUri);  // 링크만 열어도 복구되는 것 방지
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
            AuthTokens tokens = state.startsWith(CANCEL_STATE_PREFIX)  // state는 위에서 쿠키와 비교했으므로 중간에 바꿀 수 없음
                ? kakaoLoginService.cancelWithdrawal(code)
                : kakaoLoginService.login(code);

            return redirect(
                URI.create(kakaoProperties.frontendUrl()),
                expiredState,
                authCookieFactory.createAccessTokenCookie(tokens.accessToken()).toString(),
                authCookieFactory.createRefreshTokenCookie(tokens.refreshToken()).toString()
            );
        }
        catch (GeneralException e) {
            return redirect(failureUri(toErrorParam(e.getErrorCode())), expiredState);
        }
        catch (RuntimeException e) {  // 예상하지 못한 오류도 JSON 대신 로그인 화면으로
            log.error("카카오 로그인 처리 중 오류", e);

            return redirect(failureUri(ERROR_FAILED), expiredState);
        }
    }

    private ResponseEntity<Void> start(String statePrefix, Function<String, URI> toKakaoUri) {
        if (!kakaoProperties.isConfigured()) {
            log.warn("카카오 로그인 설정이 없어 시작할 수 없습니다.");

            return redirect(failureUri(ERROR_FAILED));
        }

        String state = statePrefix + stateCookieFactory.generateState();

        return redirect(toKakaoUri.apply(state), stateCookieFactory.create(state).toString());
    }

    private static String toErrorParam(BaseErrorCode errorCode) {
        if (errorCode == AuthErrorCode.WITHDRAWN_MEMBER) {
            return ERROR_WITHDRAWN;
        }
        if (errorCode == AuthErrorCode.WITHDRAWAL_CANCEL_EXPIRED) {
            return ERROR_CANCEL_EXPIRED;
        }
        if (errorCode == AuthErrorCode.NOT_WITHDRAWN_MEMBER) {
            return ERROR_NOT_WITHDRAWN;
        }

        return ERROR_FAILED;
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
