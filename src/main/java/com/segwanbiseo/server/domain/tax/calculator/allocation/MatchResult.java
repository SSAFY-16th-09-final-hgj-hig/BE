package com.segwanbiseo.server.domain.tax.calculator.allocation;

/**
 * 품목이 선택자에 해당하는지. 판단에 필요한 품목 값이 없으면 UNKNOWN
 */
public enum MatchResult {
    MATCH,
    NO_MATCH,
    UNKNOWN
}
