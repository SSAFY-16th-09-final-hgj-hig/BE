package com.segwanbiseo.server.domain.tax.dto.response;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.BucketUsage;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

public record AllowanceResponse(
    @Schema(description = "계산 근거") CalculationBasisResponse basis,
    @Schema(description = "한도 규칙별 판정") List<RuleResponse> rules,
    @Schema(description = "품목별 환산 금액과 면세 여부") List<ItemResponse> items
) {

    public record RuleResponse(
        @Schema(description = "규칙 코드", example = "KR_LIQUOR") String code,
        @Schema(description = "적용 카테고리 (비어 있으면 전체)", example = "[\"LIQUOR\"]") Set<ItemCategory> categories,
        @Schema(description = "적용 세부 분류 (비어 있으면 전체)", example = "[]") Set<String> subcategories,
        @Schema(description = "판정", example = "EXCEEDED") RuleStatus status,
        @Schema(description = "판정 불가일 때, 부족한 조건을 만족한다고 가정한 결과", example = "WITHIN")
        RuleStatus assumedStatus,
        @Schema(description = "집계 단위별 한도 사용량 (한도·사용·잔여·사용률)") List<BucketUsage> usages,
        @Schema(description = "면세할 물품을 근사로 골랐는지", example = "false") boolean approximate
    ) {
    }

    public record ItemResponse(
        @Schema(description = "품목 id", example = "1") Long itemId,
        @Schema(description = "품목명", example = "조니워커 블루") String itemName,
        @Schema(description = "카테고리", example = "LIQUOR") ItemCategory category,
        @Schema(description = "환산 금액 (한도 통화, 단가 x 수량)", example = "500.00") BigDecimal value,
        @Schema(description = "과세 대상 금액 (한도 통화)", example = "500.00") BigDecimal taxableValue,
        @Schema(description = "면세를 적용한 규칙", example = "[]") List<String> exemptedByRules
    ) {
    }
}
