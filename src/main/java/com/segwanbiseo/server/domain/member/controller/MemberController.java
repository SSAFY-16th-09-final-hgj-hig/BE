package com.segwanbiseo.server.domain.member.controller;

import com.segwanbiseo.server.domain.member.dto.request.MemberUpdateRequest;
import com.segwanbiseo.server.domain.member.dto.response.MemberResponse;
import com.segwanbiseo.server.domain.member.service.MemberService;
import com.segwanbiseo.server.global.common.response.ApiResponse;
import com.segwanbiseo.server.global.security.AuthMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "회원 API", description = "내 정보 조회, 수정")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/users")
public class MemberController {

    private final MemberService memberService;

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

}
