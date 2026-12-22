package com.segwanbiseo.server.domain.auth.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SignupRequest(

    @Schema(description = "이메일", example = "user@example.com")
    @NotBlank(message = "이메일은 필수입니다.")
    @Email(message = "이메일 형식이 올바르지 않습니다.")
    @Size(max = 255, message = "이메일은 255자 이하여야 합니다.")
    String email,

    @Schema(description = "비밀번호 (영문·숫자·특수문자 포함 8~20자, 공백 불가)", example = "Passw0rd!")
    @NotBlank(message = "비밀번호는 필수입니다.")
    @Pattern(
        regexp = "^(?=.*[A-Za-z])(?=.*\\d)(?=.*[^A-Za-z0-9\\s])\\S{8,20}$",
        message = "비밀번호는 영문·숫자·특수문자를 모두 포함한 8~20자여야 합니다."
    )
    String password,

    @Schema(description = "비밀번호 확인", example = "Passw0rd!")
    @NotBlank(message = "비밀번호 확인은 필수입니다.")
    String passwordConfirm,

    @Schema(description = "닉네임 (2~12자)", example = "세관비서")
    @NotBlank(message = "닉네임은 필수입니다.")
    @Size(min = 2, max = 12, message = "닉네임은 2~12자여야 합니다.")
    String nickname,

    @Schema(description = "거주국 (ISO 3166-1 alpha-2, 선택)", example = "KR")
    @Pattern(regexp = "^[A-Z]{2}$", message = "거주국은 대문자 2자리 국가 코드여야 합니다.")
    String residenceCountry,

    @Schema(description = "선호 통화 (ISO 4217, 선택)", example = "KRW")
    @Pattern(regexp = "^[A-Z]{3}$", message = "선호 통화는 대문자 3자리 통화 코드여야 합니다.")
    String preferredCurrency
) {

    @Schema(hidden = true)  // Swagger 요청 예시에서 숨김
    @AssertTrue(message = "비밀번호 확인이 일치하지 않습니다.")
    public boolean isPasswordConfirmed() {
        return password == null || password.equals(passwordConfirm);
    }

    @Override
    public String toString() {
        return "SignupRequest[email=" + email + ", nickname=" + nickname + "]";
    }

}
