package com.segwanbiseo.server.domain.tax.calculator.dto.result;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AdjustmentType;
import java.math.BigDecimal;

/**
 * 적용된 조정 (amount 는 감면이면 음수, 가산이면 양수)
 */
public record AppliedAdjustment(String code, AdjustmentType type, BigDecimal base, BigDecimal amount) {
}
