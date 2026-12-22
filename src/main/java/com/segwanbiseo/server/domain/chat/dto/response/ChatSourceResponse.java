package com.segwanbiseo.server.domain.chat.dto.response;

import com.segwanbiseo.server.domain.regulation.dto.response.RegulationSearchResult;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * 답변에 사용한 규정 출처. 같은 모양 그대로 ai_chat_log 에 스냅샷으로 남긴다.
 */
public record ChatSourceResponse(
    String title,
    String section,
    String sourceUrl,
    @Nullable LocalDate effectiveFrom,
    LocalDate checkedDate,
    @Schema(description = "마지막 확인일이 6개월을 넘어 \"최신 확인 필요\" 표시가 필요한지 여부")
    boolean needsRecheck
) {

    public static ChatSourceResponse from(RegulationSearchResult regulation) {
        return new ChatSourceResponse(
            regulation.title(),
            regulation.section(),
            regulation.sourceUrl(),
            regulation.effectiveFrom(),
            regulation.checkedDate(),
            regulation.needsRecheck()
        );
    }
}
