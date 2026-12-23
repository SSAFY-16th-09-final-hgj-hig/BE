package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

/**
 * 절사 규칙을 적용하는 단위
 */
public enum RoundingUnit {
    TOTAL,     // 최종 세액에만 한 번
    COMPONENT  // 물품 1개의 세금 항목마다 절사하고, 다음 세금은 절사한 금액을 기준으로 계산
}
