package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 최종 금액에 한 번만 적용하는 절사·반올림 규칙
 *
 * @param scale 소수 자릿수 (0 = 1원 단위, -1 = 10원 단위)
 * @param mode  반올림 방식 (절사는 DOWN)
 */
public record RoundingRule(int scale, RoundingMode mode) {

    public BigDecimal apply(BigDecimal amount) {
        return amount.setScale(scale, mode);
    }
}
