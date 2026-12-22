package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

import java.math.BigDecimal;

/**
 * 구간 세율의 한 구간. upTo 까지(누적 기준 금액) rate 를 적용한다. upTo 가 null 이면 끝까지.
 */
public record TaxTier(BigDecimal upTo, BigDecimal rate) {
}
