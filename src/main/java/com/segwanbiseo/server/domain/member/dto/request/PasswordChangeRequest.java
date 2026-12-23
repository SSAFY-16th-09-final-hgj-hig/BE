package com.segwanbiseo.server.domain.member.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PasswordChangeRequest(

    @Schema(description = "현재 비밀번호", example = "Passw0rd!")
    @NotBlank(message = "현재 비밀번호는 필수입니다.")
    @Size(max = 20, message = "현재 비밀번호는 20자 이하여야 합니다.")
    String currentPassword,

    @Schema(description = "새 비밀번호 (영문·숫자·특수문자 포함 8~20자, 공백 불가)", example = "NewPassw0rd!")
    @NotBlank(message = "새 비밀번호는 필수입니다.")
    @Pattern(
        regexp = "^(?=.*[A-Za-z])(?=.*\\d)(?=.*[^A-Za-z0-9\\s])\\S{8,20}$",
        message = "비밀번호는 영문·숫자·특수문자를 모두 포함한 8~20자여야 합니다."
    )
    String newPassword,

    @Schema(description = "새 비밀번호 확인", example = "NewPassw0rd!")
    @NotBlank(message = "새 비밀번호 확인은 필수입니다.")
    String newPasswordConfirm

) {

    @Schema(hidden = true)  // Swagger 요청 예시에서 숨김
    @AssertTrue(message = "새 비밀번호 확인이 일치하지 않습니다.")
    public boolean isNewPasswordConfirmed() {
        return newPassword == null || newPassword.equals(newPasswordConfirm);
    }

    @Override
    public String toString() {  // 로그에 비밀번호가 찍히는 것 방지
        return "PasswordChangeRequest[masked]";
    }

}
