package com.segwanbiseo.server.domain.policy.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 지금 쓰는 정책과 다른 점 하나
 */
public record PolicyChangeResponse(
    @Schema(description = "영역", example = "ALLOWANCE_RULE") Section section,
    @Schema(description = "항목 이름", example = "JP_LIQUOR") String key,
    @Schema(description = "변경 종류", example = "CHANGED") Type type,
    @Schema(description = "지금 정책의 값 (추가된 항목이면 null)") Object before,
    @Schema(description = "후보의 값 (없어진 항목이면 null)") Object after
) {

    public enum Section { SETTING, ALLOWANCE_RULE, TAX_STEP, ADJUSTMENT }

    public enum Type { ADDED, REMOVED, CHANGED }
}
