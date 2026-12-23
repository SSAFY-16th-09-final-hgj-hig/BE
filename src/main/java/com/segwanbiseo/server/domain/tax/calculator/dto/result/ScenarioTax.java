package com.segwanbiseo.server.domain.tax.calculator.dto.result;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeclarationScenario;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 신고 상황별 세액
 *
 * @param componentTotals     세금 항목별 합계 (조정 전)
 * @param adjustedComponents  다음 세금 계산 전에 적용한 감면까지 반영한 세금 항목별 합계
 * @param taxBeforeAdjustment 조정 전 세금 합계
 * @param unroundedTotal      조정 후, 절사·소액 미징수 적용 전
 * @param estimatedTotal      예상 세액 (절사 후, 소액 미징수 적용 전)
 * @param total               실제 납부할 세액 (소액 미징수까지 적용)
 */
public record ScenarioTax(
    DeclarationScenario scenario,
    Map<String, BigDecimal> componentTotals,
    Map<String, BigDecimal> adjustedComponents,
    BigDecimal taxBeforeAdjustment,
    List<AppliedAdjustment> adjustments,
    BigDecimal unroundedTotal,
    BigDecimal estimatedTotal,
    BigDecimal total
) {

    /**
     * 소액이라 세금 일부나 전부를 걷지 않는지
     */
    public boolean waived() {
        return total.compareTo(estimatedTotal) < 0;
    }
}
