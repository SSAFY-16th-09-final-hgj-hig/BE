package com.segwanbiseo.server.domain.auth.controller;

import com.segwanbiseo.server.domain.auth.dto.request.LoginRequest;
import com.segwanbiseo.server.domain.auth.dto.request.SignupRequest;
import com.segwanbiseo.server.domain.auth.dto.response.EmailAvailabilityResponse;
import com.segwanbiseo.server.domain.auth.dto.response.TokenResponse;
import com.segwanbiseo.server.domain.auth.service.AuthService;
import com.segwanbiseo.server.global.common.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "인증 API", description = "이메일 중복 확인, 회원가입, 로그인")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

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

    @Operation(summary = "회원가입 API", description = "가입 후 바로 로그인 처리되어 Access Token 반환")
    @PostMapping("/signup")
    public ApiResponse<TokenResponse> signup(
        @Parameter(description = "회원가입 요청 JSON")
        @Valid
        @RequestBody
        SignupRequest request
    ) {
        return ApiResponse.success(authService.signup(request));
    }

    @Operation(summary = "로그인 API", description = "이메일, 비밀번호가 맞으면 Access Token 반환, 실패 이유는 구분 안함")
    @PostMapping("/login")
    public ApiResponse<TokenResponse> login(
        @Parameter(description = "로그인 요청 JSON")
        @Valid
        @RequestBody
        LoginRequest request
    ) {
        return ApiResponse.success(authService.login(request));
    }

}
