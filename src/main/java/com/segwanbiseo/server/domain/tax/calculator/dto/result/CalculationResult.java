package com.segwanbiseo.server.domain.tax.calculator.dto.result;

import java.util.List;
import java.util.Set;

/**
 * 계산 결과
 *
 * @param ruleEvaluations 한도 규칙별 판정 (FN-21)
 * @param items           품목 행별 면세·과세·세금 (FN-22 근거)
 * @param deductionOrder  공제 배분 순서 (품목 ID)
 * @param scenarios       신고 상황별 세액 (FN-22)
 * @param splits          신고 상황별 수취자 분배 (FN-23)
 * @param warnings        경고 코드 (예: NO_TAX_STEP:12)
 * @param indeterminate   판정 불가 규칙이나 세율이 없는 품목이 있어 결과를 확정할 수 없는지
 */
public record CalculationResult(
    String jurisdictionCode,
    String limitCurrency,
    String taxCurrency,
    List<RuleEvaluation> ruleEvaluations,
    List<ItemAssessment> items,
    List<Long> deductionOrder,
    List<ScenarioTax> scenarios,
    List<ScenarioSplit> splits,
    Set<String> warnings,
    boolean indeterminate
) {
}
