package com.segwanbiseo.server.domain.member.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

public record WithdrawalRequest(
    @Schema(description = "현재 비밀번호 (이메일 가입 회원만 필수)", example = "Passw0rd!")
    @Size(max = 20, message = "비밀번호는 20자 이하여야 합니다.")
    String password,

    @Schema(description = "확인 문구 '탈퇴합니다' (소셜 회원만 필수)", example = "탈퇴합니다")
    @Size(max = 20, message = "확인 문구는 20자 이하여야 합니다.")
    String confirmText
) {
    @Override
    public String toString() {
        return "WithdrawalRequest[masked]";
    }
}
