package com.segwanbiseo.server.domain.policy.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PolicyReasonRequest(
    @Schema(description = "사유", example = "주류 한도가 세관 원문과 다름")
    @NotBlank(message = "사유는 필수입니다.") @Size(max = 500, message = "사유는 500자 이하여야 합니다.")
    String reason
) {
}
