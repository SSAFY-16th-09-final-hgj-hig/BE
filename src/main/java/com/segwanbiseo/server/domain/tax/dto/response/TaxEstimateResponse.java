package com.segwanbiseo.server.domain.tax.dto.response;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AdjustmentType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeclarationScenario;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeductionOrder;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.MeasureBasis;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStepType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxTier;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record TaxEstimateResponse(
    @Schema(description = "계산 근거") CalculationBasisResponse basis,
    @Schema(description = "금액 요약 (계산하지 못했으면 null)") SummaryResponse summary,
    @Schema(description = "신고 상황별 예상 세액") List<ScenarioResponse> scenarios,
    @Schema(description = "품목별 과세 대상과 적용 세율") List<ItemResponse> items
) {

    public record SummaryResponse(
        @Schema(description = "총액 (세금 통화)", example = "1337880") BigDecimal totalValue,
        @Schema(description = "면세·공제액 (세금 통화)", example = "1070304") BigDecimal exemptValue,
        @Schema(description = "과세 대상 금액 (세금 통화)", example = "267576") BigDecimal taxableValue,
        @Schema(description = "공제 순서 방식", example = "DOMESTIC_THEN_HIGHEST_RATE") DeductionOrder deductionOrder,
        @Schema(description = "공제한 품목 id 순서", example = "[2, 1]") List<Long> deductedItemIds
    ) {
    }

    public record ScenarioResponse(
        @Schema(description = "신고 상황", example = "SELF_REPORTED") DeclarationScenario scenario,
        @Schema(description = "감면·가산 전 세금", example = "40130") BigDecimal taxBeforeAdjustment,
        @Schema(description = "감면(음수)·가산(양수) 내역") List<AdjustmentResponse> adjustments,
        @Schema(description = "세금 항목별 금액 (먼저 적용하는 감면 반영)") Map<String, BigDecimal> components,
        @Schema(description = "예상 세액 (소액 미징수 전)", example = "28090") BigDecimal estimatedTotal,
        @Schema(description = "실제 납부할 세액", example = "28090") BigDecimal total,
        @Schema(description = "소액이라 세금 일부나 전부를 걷지 않는지", example = "false") boolean waived
    ) {
    }

    public record AdjustmentResponse(
        @Schema(description = "조정 코드", example = "SELF_REPORT") String code,
        @Schema(description = "종류", example = "REDUCTION") AdjustmentType type,
        @Schema(description = "기준 금액", example = "40130") BigDecimal base,
        @Schema(description = "조정 금액", example = "-12039") BigDecimal amount
    ) {
    }

    public record ItemResponse(
        @Schema(description = "품목 id", example = "1") Long itemId,
        @Schema(description = "품목명", example = "코트") String itemName,
        @Schema(description = "카테고리", example = "GENERAL") ItemCategory category,
        @Schema(description = "면세·공제액 (세금 통화)", example = "1070304") BigDecimal exemptValue,
        @Schema(description = "과세 대상 금액 (세금 통화)", example = "267576") BigDecimal taxableValue,
        @Schema(description = "면세를 적용한 규칙", example = "[\"KR_GENERAL\"]") List<String> exemptedByRules,
        @Schema(description = "세금 항목별 금액 (감면·가산 전)") Map<String, BigDecimal> taxComponents,
        @Schema(description = "품목 세금 합계 (감면·가산 전)", example = "48160") BigDecimal tax,
        @Schema(description = "적용한 세율") List<RateResponse> rates
    ) {
    }

    public record RateResponse(
        @Schema(description = "세금 항목 코드 (SIMPLE 간이세율, CUSTOMS 관세, LIQUOR_TAX 주세, VAT 부가세 등)",
            example = "SIMPLE") String component,
        @Schema(description = "계산 방식", example = "RATE") TaxStepType type,
        @Schema(description = "기준 금액이 되는 항목 (BASE 는 과세 대상 금액)", example = "[\"BASE\"]") List<String> baseRefs,
        @Schema(description = "세율 (정률)", example = "0.18") BigDecimal rate,
        @Schema(description = "구간별 세율 (구간 세율)") List<TaxTier> tiers,
        @Schema(description = "단위당 세액 (정액)", example = "885.7") BigDecimal amountPerUnit,
        @Schema(description = "정액 세금의 측정 기준", example = "VOLUME_ML") MeasureBasis unitBasis,
        @Schema(description = "정액 세금의 단위 크기", example = "1000") BigDecimal perQuantity
    ) {
    }
}
