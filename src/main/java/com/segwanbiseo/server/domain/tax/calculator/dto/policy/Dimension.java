package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

/**
 * 한도를 비교하는 측정 차원
 */
public enum Dimension {
    VALUE,       // 금액 (한도 통화)
    VOLUME,      // 용량 (ml)
    COUNT,       // 개수 (개비 등)
    MASS,        // 중량 (g)
    EQUIVALENT   // 환산 단위 (예: 궐련 1개비 = 1, 시가 1개비 = 4)
}
