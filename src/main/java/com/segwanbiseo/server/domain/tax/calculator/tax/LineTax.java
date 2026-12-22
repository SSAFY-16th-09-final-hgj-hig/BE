package com.segwanbiseo.server.domain.tax.calculator.tax;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

/**
 * 품목 행 하나의 세금 항목별 금액 (절사 전)
 *
 * @param noStep  과세 대상이 있는데 적용할 세금 단계가 하나도 없음 (세율 미확보)
 * @param missing 측정값(용량·중량)이 없어 계산하지 못한 세금 항목
 */
public record LineTax(Map<String, BigDecimal> components, boolean noStep, Set<String> missing) {

    public BigDecimal total() {
        return components.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
