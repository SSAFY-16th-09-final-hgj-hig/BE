package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

import java.math.BigDecimal;

/**
 * 환산 단위 한도에서 세부 분류 하나가 몇 단위로 계산되는지
 * 예) 시가: basis=PIECE, factor=4 -> 시가 1개비를 4 단위로 계산
 */
public record Equivalence(MeasureBasis basis, BigDecimal factor) {
}
