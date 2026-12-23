package com.segwanbiseo.server.domain.member.controller;

import com.segwanbiseo.server.domain.member.dto.request.MemberUpdateRequest;
import com.segwanbiseo.server.domain.member.dto.request.PasswordChangeRequest;
import com.segwanbiseo.server.domain.member.dto.request.WithdrawalRequest;
import com.segwanbiseo.server.domain.member.dto.response.MemberResponse;
import com.segwanbiseo.server.domain.member.service.MemberService;
import com.segwanbiseo.server.global.common.response.ApiResponse;
import com.segwanbiseo.server.global.security.AuthMember;
import com.segwanbiseo.server.global.security.cookie.AuthCookieFactory;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "회원 API", description = "내 정보 조회, 수정, 비밀번호 변경, 탈퇴")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/users")
public class MemberController {

    private final MemberService memberService;
    private final AuthCookieFactory authCookieFactory;

    @Operation(summary = "내 정보 조회 API", description = "로그인한 회원의 정보를 조회, 로그인 여부 확인에도 사용")
    @GetMapping("/me")
    public ApiResponse<MemberResponse> getMe(@AuthenticationPrincipal AuthMember authMember) {
        return ApiResponse.success(memberService.getMe(authMember.memberId()));
    }

    @Operation(summary = "내 정보 수정 API", description = "닉네임, 거주국, 선호 통화 중 요청한 값만 수정")
    @PatchMapping("/me")
    public ApiResponse<MemberResponse> updateMe(
        @AuthenticationPrincipal AuthMember authMember,
        @Parameter(description = "내 정보 수정 요청 JSON")
        @Valid
        @RequestBody
        MemberUpdateRequest request
    ) {
        return ApiResponse.success(memberService.updateMe(authMember.memberId(), request));
    }

    @Operation(summary = "비밀번호 변경 API", description = "현재 비밀번호를 확인하고 변경, 모든 기기에서 로그아웃되므로 다시 로그인 필요 (소셜 회원은 불가)")
    @PatchMapping("/me/password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
        @AuthenticationPrincipal AuthMember authMember,
        @Parameter(description = "비밀번호 변경 요청 JSON")
        @Valid
        @RequestBody
        PasswordChangeRequest request
    ) {
        memberService.changePassword(authMember.memberId(), request);

        return withExpiredCookies();
    }

    @Operation(summary = "회원 탈퇴 API", description = "이메일 가입 회원은 비밀번호, 소셜 회원은 확인 문구로 확인, 30일 안에 철회 가능")
    @PostMapping("/me/withdrawal")
    public ResponseEntity<ApiResponse<Void>> withdraw(
        @AuthenticationPrincipal AuthMember authMember,
        @Parameter(description = "회원 탈퇴 요청 JSON")
        @Valid
        @RequestBody
        WithdrawalRequest request
    ) {
        memberService.withdraw(authMember.memberId(), request);

        return withExpiredCookies();
    }

    private ResponseEntity<ApiResponse<Void>> withExpiredCookies() {  // 지금 기기의 토큰 쿠키 삭제
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE,
                authCookieFactory.expireAccessTokenCookie().toString(),
                authCookieFactory.expireRefreshTokenCookie().toString())
            .body(ApiResponse.success());
    }

}
