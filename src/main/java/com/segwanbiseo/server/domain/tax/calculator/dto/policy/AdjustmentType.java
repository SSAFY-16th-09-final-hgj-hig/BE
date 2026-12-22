package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

/**
 * 세금 합계에 대한 조정
 */
public enum AdjustmentType {
    REDUCTION,   // 기준 x 비율 만큼 감면 (상한 cap)
    SURCHARGE,   // 기준 x 비율 만큼 가산 (상한 cap)
    WAIVE_BELOW  // 기준이 threshold 미만이면 기준 전액 면제 (최저한)
}
