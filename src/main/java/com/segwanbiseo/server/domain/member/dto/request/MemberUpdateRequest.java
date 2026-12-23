package com.segwanbiseo.server.domain.member.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record MemberUpdateRequest(
    @Schema(description = "닉네임 (2~12자, 생략하면 유지)", example = "세관비서")
    @Size(min = 2, max = 12, message = "닉네임은 2~12자여야 합니다.")
    @Pattern(regexp = ".*\\S.*", message = "닉네임은 공백만 입력할 수 없습니다.")
    String nickname,

    @Schema(description = "거주국 (ISO 3166-1 alpha-2, 생략하면 유지)", example = "KR")
    @Pattern(regexp = "^[A-Z]{2}$", message = "거주국은 대문자 2자리 국가 코드여야 합니다.")
    String residenceCountry,

    @Schema(description = "선호 통화 (ISO 4217, 생략하면 유지)", example = "KRW")
    @Pattern(regexp = "^[A-Z]{3}$", message = "선호 통화는 대문자 3자리 통화 코드여야 합니다.")
    String preferredCurrency
) {
}
