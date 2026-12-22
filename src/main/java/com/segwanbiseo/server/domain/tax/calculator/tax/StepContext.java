package com.segwanbiseo.server.domain.tax.calculator.tax;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * 품목 행을 공제 순서대로 처리하는 동안 유지되는 상태 (구간 세율의 누적 기준 금액)
 */
public class StepContext {

    private final Map<String, BigDecimal> cumulativeBase = new HashMap<>();

    public BigDecimal cumulative(String component) {
        return cumulativeBase.getOrDefault(component, BigDecimal.ZERO);
    }

    public void accumulate(String component, BigDecimal base) {
        cumulativeBase.merge(component, base, BigDecimal::add);
    }
}
