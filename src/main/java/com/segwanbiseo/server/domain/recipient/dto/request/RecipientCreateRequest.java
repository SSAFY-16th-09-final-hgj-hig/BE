package com.segwanbiseo.server.domain.recipient.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RecipientCreateRequest(

    @Schema(description = "수취자 이름 (태그)", example = "엄마")
    @NotBlank(message = "수취자 이름은 필수입니다.")
    @Size(max = 10, message = "수취자 이름은 10자 이하여야 합니다.")
    String name
) {
}
