package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

import java.math.BigDecimal;

/**
 * 한도 이내 판정에 쓰는 비교 연산자
 */
public enum Comparison {
    LT,   // 미만
    LTE;  // 이하

    public boolean within(BigDecimal used, BigDecimal limit) {
        int compared = used.compareTo(limit);
        return this == LT ? compared < 0 : compared <= 0;
    }
}
