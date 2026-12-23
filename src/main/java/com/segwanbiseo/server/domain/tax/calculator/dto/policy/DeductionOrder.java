package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

/**
 * 기본 공제(초과분 과세)를 물품에 배분하는 순서 (D5)
 */
public enum DeductionOrder {
    HIGHEST_RATE_FIRST,  // 실효 세율이 높은 물품부터, 같으면 비싼 물품부터 공제 (여행자에게 유리)
    INPUT_ORDER          // 입력 순서대로
}
