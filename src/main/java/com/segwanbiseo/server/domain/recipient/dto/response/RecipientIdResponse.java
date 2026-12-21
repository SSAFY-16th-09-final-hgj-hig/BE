package com.segwanbiseo.server.domain.recipient.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

public record RecipientIdResponse(
    @Schema(description = "수취자 ID", example = "2") Long recipientId
) {
}
