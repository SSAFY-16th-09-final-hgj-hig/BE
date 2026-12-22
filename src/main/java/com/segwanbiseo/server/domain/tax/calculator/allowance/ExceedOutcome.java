package com.segwanbiseo.server.domain.tax.calculator.allowance;

/**
 * 과세 방식 전략의 처리 결과
 *
 * @param approximate 정확한 최적해 대신 근사로 처리했는지 (결과에 표시해 사용자에게 알린다)
 * @param terminate   이후 규칙을 더 적용하지 않는지 (ALL_FULL)
 */
public record ExceedOutcome(boolean approximate, boolean terminate) {

    public static final ExceedOutcome EXACT = new ExceedOutcome(false, false);
    public static final ExceedOutcome APPROXIMATE = new ExceedOutcome(true, false);
    public static final ExceedOutcome TERMINATE = new ExceedOutcome(false, true);
}
