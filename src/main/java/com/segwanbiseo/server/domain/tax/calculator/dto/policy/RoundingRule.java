package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 절사·반올림 규칙. 최종 금액에는 항상 적용하고, 세금 항목에는 unit 이 COMPONENT 일 때만 적용한다.
 *
 * @param scale 소수 자릿수 (0 = 1원 단위, -1 = 10원 단위)
 * @param mode  반올림 방식 (절사는 DOWN)
 * @param unit  적용 단위
 */
public record RoundingRule(int scale, RoundingMode mode, RoundingUnit unit) {

    public RoundingRule {
        unit = unit == null ? RoundingUnit.TOTAL : unit;
    }

    public RoundingRule(int scale, RoundingMode mode) {
        this(scale, mode, RoundingUnit.TOTAL);
    }

    public BigDecimal apply(BigDecimal amount) {
        return amount.setScale(scale, mode);
    }
}
