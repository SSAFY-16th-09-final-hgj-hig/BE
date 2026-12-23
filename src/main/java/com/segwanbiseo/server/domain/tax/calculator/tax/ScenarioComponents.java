package com.segwanbiseo.server.domain.tax.calculator.tax;

import com.segwanbiseo.server.domain.tax.calculator.dto.result.AppliedAdjustment;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 다음 세금 계산 전에 적용하는 감면까지 반영한 세금 항목별 합계
 *
 * @param totals  감면을 반영한 세금 항목별 합계
 * @param applied 적용한 감면
 */
public record ScenarioComponents(Map<String, BigDecimal> totals, List<AppliedAdjustment> applied) {
}
