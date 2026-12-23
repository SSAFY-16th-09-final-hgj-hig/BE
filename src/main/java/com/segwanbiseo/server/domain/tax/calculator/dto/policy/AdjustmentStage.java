package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

/**
 * 조정을 적용하는 시점
 */
public enum AdjustmentStage {
    AFTER_TAXES,       // 모든 세금을 계산한 뒤 합계에 적용
    BEFORE_NEXT_TAXES  // 참조한 세금 항목에 먼저 적용하고, 줄어든 금액으로 다음 세금을 계산 (감면만 가능)
}
