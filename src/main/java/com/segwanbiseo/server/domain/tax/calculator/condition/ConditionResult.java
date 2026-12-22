package com.segwanbiseo.server.domain.tax.calculator.condition;

/**
 * 조건 판정 결과. 필요한 입력이 없으면 UNKNOWN
 */
public enum ConditionResult {
    TRUE,
    FALSE,
    UNKNOWN;

    public static ConditionResult of(boolean value) {
        return value ? TRUE : FALSE;
    }
}
