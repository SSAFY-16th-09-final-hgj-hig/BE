package com.segwanbiseo.server.domain.regulation.dto.response;

import com.segwanbiseo.server.domain.regulation.entity.SourceTier;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * 검색된 규정 조각. AI 답변의 근거와 출처 표시에 사용한다.
 *
 * @param needsRecheck 마지막 확인일이 오래되어 "최신 확인 필요" 안내가 필요한지 여부
 */
public record RegulationSearchResult(
    Long documentId,
    String title,
    String section,
    String content,
    String countryCode,
    SourceTier sourceTier,
    String sourceUrl,
    @Nullable LocalDate effectiveFrom,
    LocalDate checkedDate,
    boolean needsRecheck,
    double score
) {
}
