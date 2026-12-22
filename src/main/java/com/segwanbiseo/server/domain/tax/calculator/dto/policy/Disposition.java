package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

/**
 * 규칙에서 면세되지 않은 물품을 어떻게 넘기는지
 */
public enum Disposition {
    TAXABLE,     // 바로 과세 대상
    NEXT_RULES   // 다음 규칙(예: 기본 면세 한도)으로 넘김
}
