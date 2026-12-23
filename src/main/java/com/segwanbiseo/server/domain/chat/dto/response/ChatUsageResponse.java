package com.segwanbiseo.server.domain.chat.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

public record ChatUsageResponse(
    @Schema(description = "하루 질문 한도", example = "20")
    int dailyLimit,
    @Schema(description = "오늘 사용한 횟수", example = "1")
    int usedCount,
    @Schema(description = "오늘 남은 횟수", example = "19")
    int remainingCount
) {

    public static ChatUsageResponse of(int dailyLimit, int usedCount) {
        // 한도 설정을 낮춘 날에는 사용 횟수가 한도보다 클 수 있다
        return new ChatUsageResponse(dailyLimit, usedCount, Math.max(0, dailyLimit - usedCount));
    }
}
