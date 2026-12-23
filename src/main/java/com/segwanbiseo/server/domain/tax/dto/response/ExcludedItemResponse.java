package com.segwanbiseo.server.domain.tax.dto.response;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.policy.entity.CoverageLevel;
import io.swagger.v3.oas.annotations.media.Schema;

public record ExcludedItemResponse(
    @Schema(description = "품목 id", example = "1") Long itemId,
    @Schema(description = "품목명", example = "조니워커 블루") String itemName,
    @Schema(description = "카테고리", example = "LIQUOR") ItemCategory category,
    @Schema(description = "카테고리 지원 수준", example = "GUIDE_ONLY") CoverageLevel coverage,
    @Schema(description = "제외한 이유", example = "NOT_SUPPORTED") Reason reason
) {

    public enum Reason {
        NOT_SUPPORTED,           // 관할이 이 카테고리의 계산을 지원하지 않음
        EXCHANGE_RATE_NOT_FOUND  // 통화의 환율이 없음
    }
}
