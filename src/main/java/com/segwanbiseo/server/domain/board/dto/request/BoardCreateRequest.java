package com.segwanbiseo.server.domain.board.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "게시글 작성 요청")
public record BoardCreateRequest(

    @Schema(description = "제목", example = "첫 게시글입니다")
    @NotBlank(message = "제목은 필수입니다.")
    @Size(max = 100, message = "제목은 100자 이하여야 합니다.")
    String title,

    @Schema(description = "내용", example = "게시글 내용입니다.")
    @NotBlank(message = "내용은 필수입니다.")
    String content,

    @Schema(description = "작성자", example = "홍길동")
    @NotBlank(message = "작성자는 필수입니다.")
    @Size(max = 30, message = "작성자는 30자 이하여야 합니다.")
    String writer
) {
}
