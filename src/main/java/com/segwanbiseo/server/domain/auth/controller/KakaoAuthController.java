package com.segwanbiseo.server.domain.auth.controller;

import com.segwanbiseo.server.domain.auth.oauth.OAuthStateCookieFactory;
import com.segwanbiseo.server.domain.auth.oauth.kakao.KakaoClient;
import com.segwanbiseo.server.domain.auth.oauth.kakao.KakaoProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@Slf4j
@Tag(name = "카카오 로그인 API", description = "브라우저 이동으로 호출 (fetch, Swagger 실행 불가)")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/auth/kakao")
public class KakaoAuthController {

    private static final String ERROR_FAILED = "kakao_failed";

    private final KakaoProperties kakaoProperties;
    private final KakaoClient kakaoClient;
    private final OAuthStateCookieFactory stateCookieFactory;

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
