package com.segwanbiseo.server.domain.recipient.dto.request;

import com.segwanbiseo.server.domain.recipient.entity.Recipient;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RecipientCreateRequest(

    @Schema(description = "수취자 이름이나 관계", example = "회사 김대리님")
    @NotBlank(message = "수취자 이름은 필수입니다.")
    @Size(max = Recipient.NAME_MAX_LENGTH, message = "수취자 이름은 30자 이하여야 합니다.")
    String name
) {
}
