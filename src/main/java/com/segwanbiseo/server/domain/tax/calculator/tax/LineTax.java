package com.segwanbiseo.server.domain.tax.calculator.tax;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 품목 행 하나의 세금 항목별 금액
 *
 * @param noStep  과세 대상이 있는데 적용할 세금 단계가 하나도 없음 (세율 미확보)
 * @param missing 측정값(용량·중량)이 없어 계산하지 못한 세금 항목
 * @param overLimit 물품 1개 가격이 세율의 적용 상한을 넘어 계산하지 못한 세금 항목
 */
public record LineTax(Map<String, BigDecimal> components, boolean noStep, Set<String> missing,
                      Set<String> overLimit) {

    public BigDecimal total() {
        return components.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * 물품 1개씩 계산한 세금을 품목 행으로 합친다.
     */
    public static LineTax merge(List<LineTax> parts) {
        if (parts.size() == 1) {
            return parts.getFirst();
        }
        Map<String, BigDecimal> components = new LinkedHashMap<>();
        Set<String> missing = new LinkedHashSet<>();
        Set<String> overLimit = new LinkedHashSet<>();
        boolean noStep = false;
        for (LineTax part : parts) {
            part.components().forEach((key, value) -> components.merge(key, value, BigDecimal::add));
            missing.addAll(part.missing());
            overLimit.addAll(part.overLimit());
            noStep |= part.noStep();
        }
        return new LineTax(components, noStep, missing, overLimit);
    }
}
