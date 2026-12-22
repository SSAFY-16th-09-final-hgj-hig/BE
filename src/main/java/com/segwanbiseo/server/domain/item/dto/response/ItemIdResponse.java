package com.segwanbiseo.server.domain.item.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

public record ItemIdResponse(
    @Schema(description = "품목 id", example = "1") Long itemId
) {
}
