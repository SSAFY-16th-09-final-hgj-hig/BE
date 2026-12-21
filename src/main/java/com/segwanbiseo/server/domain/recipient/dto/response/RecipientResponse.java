package com.segwanbiseo.server.domain.recipient.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

public record RecipientResponse(
    @Schema(description = "수취자 ID", example = "2") Long recipientId,
    @Schema(description = "수취자 이름", example = "엄마") String name,
    @Schema(description = "본인 여부 (본인은 삭제 불가)", example = "false") boolean isSelf
) {
}
