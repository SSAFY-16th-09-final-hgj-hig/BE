package com.segwanbiseo.server.domain.board.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import lombok.Builder;

@Builder
public record BoardDetailResponse(
    @Schema(description = "게시글 ID", example = "1") Long boardId,
    @Schema(description = "제목", example = "첫 게시글입니다") String title,
    @Schema(description = "내용", example = "게시글 내용입니다.") String content,
    @Schema(description = "작성자", example = "홍길동") String writer,
    @Schema(description = "조회수", example = "3") long viewCount,
    @Schema(description = "작성 시각", example = "2026-12-14T12:00:00") LocalDateTime createdAt,
    @Schema(description = "수정 시각", example = "2026-12-14T12:30:00") LocalDateTime updatedAt
) {
}
