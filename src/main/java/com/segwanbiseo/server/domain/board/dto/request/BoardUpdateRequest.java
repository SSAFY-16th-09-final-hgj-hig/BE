package com.segwanbiseo.server.domain.board.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/**
 * PATCH 요청: 보낸 필드만 수정한다. (null 인 필드는 변경하지 않음)
 */
@Schema(description = "게시글 수정 요청 (보낸 필드만 수정)")
public record BoardUpdateRequest(

    @Schema(description = "제목", example = "수정된 제목")
    @Size(min = 1, max = 100, message = "제목은 1자 이상 100자 이하여야 합니다.")
    String title,

    @Schema(description = "내용", example = "수정된 내용입니다.")
    @Size(min = 1, message = "내용은 1자 이상이어야 합니다.")
    String content
) {
}
