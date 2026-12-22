package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

/**
 * 세액을 따로 계산하는 신고 상황
 */
public enum DeclarationScenario {
    SELF_REPORTED,  // 자진신고
    UNDECLARED      // 미신고 후 적발
}
