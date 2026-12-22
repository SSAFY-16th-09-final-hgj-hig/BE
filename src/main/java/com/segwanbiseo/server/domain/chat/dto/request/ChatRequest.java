package com.segwanbiseo.server.domain.chat.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRequest(
    @Schema(description = "세관 규정 질문 (500자 이하)", example = "위스키 3병 사도 돼?")
    @NotBlank(message = "질문을 입력해 주세요.")
    @Size(max = 500, message = "질문은 500자 이하여야 합니다.")
    String question
) {
}
