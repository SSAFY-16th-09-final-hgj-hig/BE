package com.segwanbiseo.server.domain.board.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import lombok.Builder;

/**
 * 목록 조회용 응답. 목록에는 본문(content)을 내려주지 않는다.
 */
@Builder
@Schema(description = "게시글 목록 항목")
public record BoardSummaryResponse(
    @Schema(description = "게시글 ID", example = "1") Long boardId,
    @Schema(description = "제목", example = "첫 게시글입니다") String title,
    @Schema(description = "작성자", example = "홍길동") String writer,
    @Schema(description = "조회수", example = "3") long viewCount,
    @Schema(description = "작성 시각") LocalDateTime createdAt
) {
}
