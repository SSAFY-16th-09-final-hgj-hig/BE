package com.segwanbiseo.server.domain.tax.calculator.dto.result;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeclarationScenario;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 신고 상황별 세액
 *
 * @param componentTotals 세금 항목별 합계 (조정 전)
 * @param taxBeforeAdjustment 조정 전 세금 합계
 * @param unroundedTotal  조정 후, 절사 전
 * @param total           최종 세액 (절사 규칙 한 번 적용)
 */
public record ScenarioTax(
    DeclarationScenario scenario,
    Map<String, BigDecimal> componentTotals,
    BigDecimal taxBeforeAdjustment,
    List<AppliedAdjustment> adjustments,
    BigDecimal unroundedTotal,
    BigDecimal total
) {
}
