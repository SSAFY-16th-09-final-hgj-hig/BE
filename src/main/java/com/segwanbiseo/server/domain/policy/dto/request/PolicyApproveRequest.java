package com.segwanbiseo.server.domain.policy.dto.request;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.policy.entity.CoverageLevel;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Map;

public record PolicyApproveRequest(
    @Schema(description = "바꿀 카테고리 지원 수준. 넣지 않은 카테고리는 지금 수준을 유지한다. 승인 즉시 적용된다",
        example = "{\"LIQUOR\": \"ALLOWANCE_CHECK\"}")
    Map<ItemCategory, @NotNull(message = "지원 수준은 필수입니다.") CoverageLevel> coverages,
    @Schema(description = "검토 의견", example = "세관 안내 페이지와 대조함")
    @Size(max = 500, message = "검토 의견은 500자 이하여야 합니다.")
    String note
) {

    public PolicyApproveRequest {
        coverages = coverages == null ? Map.of() : coverages;
    }
}
