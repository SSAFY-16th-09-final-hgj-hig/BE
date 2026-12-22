package com.segwanbiseo.server.domain.tax.calculator.dto.result;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceUnit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Dimension;
import java.math.BigDecimal;

/**
 * 한도 하나의 사용량 (모두 기준 단위: 금액, ml, 개, g, 환산 단위)
 *
 * @param usageRate 사용률 (used / limit, 소수 4자리)
 */
public record LimitUsage(
    AllowanceUnit unit,
    Dimension dimension,
    BigDecimal limit,
    BigDecimal used,
    BigDecimal remaining,
    BigDecimal usageRate,
    boolean exceeded
) {
}
