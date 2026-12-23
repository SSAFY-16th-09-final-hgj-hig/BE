package com.segwanbiseo.server.domain.auth.controller;

import com.segwanbiseo.server.domain.auth.dto.request.LoginRequest;
import com.segwanbiseo.server.domain.auth.dto.request.SignupRequest;
import com.segwanbiseo.server.domain.auth.dto.response.EmailAvailabilityResponse;
import com.segwanbiseo.server.domain.auth.service.AuthService;
import com.segwanbiseo.server.domain.auth.service.AuthTokens;
import com.segwanbiseo.server.global.common.response.ApiResponse;
import com.segwanbiseo.server.global.security.cookie.AuthCookieFactory;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "인증 API", description = "이메일 중복 확인, 회원가입, 로그인, 탈퇴 철회")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthCookieFactory authCookieFactory;

    @Operation(summary = "이메일 중복 확인 API", description = "이미 가입된 (탈퇴 유예 포함) 이메일이면 available=false")
    @GetMapping("/email-availability")
    public ApiResponse<EmailAvailabilityResponse> checkEmailAvailability(
        @Parameter(description = "확인할 이메일", example = "user@example.com")
        @RequestParam("email")
        @NotBlank(message = "이메일은 필수입니다.")
        @Email(message = "이메일 형식이 올바르지 않습니다.")
        @Size(max = 255, message = "이메일은 255자 이하여야 합니다.")
        String email
    ) {
        return ApiResponse.success(authService.checkEmailAvailability(email));
    }

    @Operation(summary = "회원가입 API", description = "가입 후 바로 로그인 처리되어 Access, Refresh Token을 HttpOnly 쿠키로 전달")
    @PostMapping("/signup")
    public ResponseEntity<ApiResponse<Void>> signup(
        @Parameter(description = "회원가입 요청 JSON")
        @Valid
        @RequestBody
        SignupRequest request
    ) {
        return withTokenCookies(authService.signup(request));
    }

    @Operation(summary = "로그인 API", description = "이메일, 비밀번호가 맞으면 Access, Refresh Token을 HttpOnly 쿠키로 전달, 실패 이유는 구분 안함")
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<Void>> login(
        @Parameter(description = "로그인 요청 JSON")
        @Valid
        @RequestBody
        LoginRequest request
    ) {
        return withTokenCookies(authService.login(request));
    }

    @Operation(summary = "탈퇴 철회 API", description = "이메일, 비밀번호를 확인하고 30일 안이면 계정을 복구한 뒤 바로 로그인 처리")
    @PostMapping("/withdrawal/cancel")
    public ResponseEntity<ApiResponse<Void>> cancelWithdrawal(
        @Parameter(description = "탈퇴 철회 요청 JSON")
        @Valid
        @RequestBody
        LoginRequest request
    ) {
        return withTokenCookies(authService.cancelWithdrawal(request));
    }

    @Operation(summary = "토큰 재발급 API", description = "Refresh Token 쿠키를 확인하고 두 토큰을 새 쿠키로 교체, 사용한 Refresh Token은 폐기")
    @PostMapping("/reissue")
    public ResponseEntity<ApiResponse<Void>> reissue(
        @Parameter(hidden = true)  // 브라우저가 자동으로 보내는 값
        @CookieValue(name = AuthCookieFactory.REFRESH_TOKEN_COOKIE, required = false)  // 쿠키가 없으면 null -> 다른 실패와 같은 401
        String refreshToken
    ) {
        return withTokenCookies(authService.reissue(refreshToken));
    }

    @Operation(summary = "로그아웃 API", description = "Refresh Token을 폐기하고 두 토큰 쿠키를 삭제, 이미 로그아웃된 상태여도 성공으로 응답")
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
        @Parameter(hidden = true)  // 브라우저가 자동으로 보내는 값
        @CookieValue(name = AuthCookieFactory.REFRESH_TOKEN_COOKIE, required = false)
        String refreshToken
    ) {
        authService.logout(refreshToken);

        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE,
                authCookieFactory.expireAccessTokenCookie().toString(),
                authCookieFactory.expireRefreshTokenCookie().toString())
            .body(ApiResponse.success());
    }

    private ResponseEntity<ApiResponse<Void>> withTokenCookies(AuthTokens tokens) {  // 토큰은 쿠키로만 전달, 본문에는 미포함
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE,
                authCookieFactory.createAccessTokenCookie(tokens.accessToken()).toString(),
                authCookieFactory.createRefreshTokenCookie(tokens.refreshToken()).toString())
            .body(ApiResponse.success());
    }

}
