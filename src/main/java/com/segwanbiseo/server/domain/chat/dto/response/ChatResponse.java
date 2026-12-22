package com.segwanbiseo.server.domain.chat.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record ChatResponse(
    String answer,
    @Schema(description = "모든 답변에 함께 보여줄 안내 문구")
    String disclaimer,
    @Schema(description = "답변에 사용한 규정. 확인된 근거가 없으면 빈 배열")
    List<ChatSourceResponse> sources,
    @Schema(description = "오늘 남은 질문 횟수", example = "19")
    int remainingCount,
    @Schema(description = "하루 질문 한도", example = "20")
    int dailyLimit
) {
}
