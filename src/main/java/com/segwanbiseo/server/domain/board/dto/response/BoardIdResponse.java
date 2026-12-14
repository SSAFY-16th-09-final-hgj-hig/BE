package com.segwanbiseo.server.domain.board.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

public record BoardIdResponse(
    @Schema(description = "게시글 ID", example = "1") Long boardId
) {
}
