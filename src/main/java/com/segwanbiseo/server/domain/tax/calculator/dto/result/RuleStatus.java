package com.segwanbiseo.server.domain.tax.calculator.dto.result;

/**
 * 한도 규칙 판정 결과
 */
public enum RuleStatus {
    WITHIN,         // 모든 집계 단위가 한도 이내
    EXCEEDED,       // 한도를 넘은 집계 단위가 있음
    INDETERMINATE,  // 필요한 입력이 없어 확정할 수 없음 (assumedStatus 에 가정한 결과)
    INELIGIBLE,     // 적용 조건을 만족하지 않음 (예: 미성년자 주류)
    NO_ITEMS        // 해당 품목 없음
}
