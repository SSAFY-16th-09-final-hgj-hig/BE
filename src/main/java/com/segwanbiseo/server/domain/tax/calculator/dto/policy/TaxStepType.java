package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

/**
 * 세금 단계의 계산 방식
 */
public enum TaxStepType {
    RATE,      // 기준 금액 x 세율 (앞 단계 결과를 기준으로 쓰면 누적 과세)
    TIERED,    // 구간별 세율 (전체 과세 대상 금액을 공제 순서대로 누적해서 구간 적용)
    PER_UNIT   // 측정값(용량·개수·중량) x 단위당 정액
}
