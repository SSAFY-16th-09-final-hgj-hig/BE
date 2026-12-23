package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

/**
 * 세액을 따로 계산하는 신고 상황
 */
public enum DeclarationScenario {
    SELF_REPORTED,       // 자진신고
    UNDECLARED,          // 미신고 후 적발
    REPEATED_UNDECLARED  // 반복 미신고 후 적발 (한국: 2년 안에 2회 이상). 정책에 따로 정한 가산이 있을 때만 계산한다
}
