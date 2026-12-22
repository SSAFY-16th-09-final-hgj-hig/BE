package com.segwanbiseo.server.domain.auth.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(

    @Schema(description = "이메일", example = "user@example.com")
    @NotBlank(message = "이메일은 필수입니다.")
    @Size(max = 255, message = "이메일은 255자 이하여야 합니다.")
    String email,

    @Schema(description = "비밀번호", example = "Passw0rd!")
    @NotBlank(message = "비밀번호는 필수입니다.")
    @Size(max = 20, message = "비밀번호는 20자 이하여야 합니다.")  // 회원가입 상한에 맞춤 (느린 해시 DoS 방지)
    String password

) {

    @Override
    public String toString() {  // 비밀번호 로그 유출 방지
        return "LoginRequest[email=" + email + "]";
    }

}
