package com.segwanbiseo.server.domain.member.dto.response;

import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record MemberResponse(
    @Schema(description = "이메일 (소셜 회원은 없을 수 있음)", example = "user@example.com") String email,
    @Schema(description = "닉네임", example = "세관비서") String nickname,
    @Schema(description = "로그인 방식", example = "LOCAL") AuthProvider authProvider,
    @Schema(description = "거주국 (ISO 3166-1 alpha-2)", example = "KR") String residenceCountry,
    @Schema(description = "선호 통화 (ISO 4217)", example = "KRW") String preferredCurrency,
    @Schema(description = "가입 일시", example = "2026-12-23T10:00:00") LocalDateTime createdAt
) {
}
