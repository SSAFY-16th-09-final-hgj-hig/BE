package com.segwanbiseo.server.domain.tax.calculator.support;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 계산 중 BigDecimal 연산 규칙. 중간 단계는 절사하지 않고 넉넉한 자릿수로 나눈다.
 */
public final class Decimals {

    public static final int SCALE = 20;
    private static final int REPORT_SCALE = 6;
    private static final int NOISE_GUARD_DIGITS = 8;

    private Decimals() {
    }

    public static BigDecimal div(BigDecimal dividend, BigDecimal divisor) {
        return dividend.divide(divisor, SCALE, RoundingMode.HALF_EVEN);
    }

    public static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    public static boolean isPositive(BigDecimal value) {
        return value != null && value.signum() > 0;
    }

    public static BigDecimal min(BigDecimal a, BigDecimal b) {
        return a.compareTo(b) <= 0 ? a : b;
    }

    public static BigDecimal max(BigDecimal a, BigDecimal b) {
        return a.compareTo(b) >= 0 ? a : b;
    }

    /**
     * 나눗셈에서 생긴 끝자리 오차(999.99999999999999999)를 걷어낸다. 최종 절사 직전에만 쓴다.
     */
    public static BigDecimal removeNoise(BigDecimal value, int targetScale) {
        return value.setScale(Math.max(targetScale, 0) + NOISE_GUARD_DIGITS, RoundingMode.HALF_UP);
    }

    /**
     * 결과에 보여 줄 중간 금액 (절사하지 않은 값을 소수 6자리로 정리)
     */
    public static BigDecimal report(BigDecimal value) {
        return value.setScale(REPORT_SCALE, RoundingMode.HALF_UP);
    }
}
