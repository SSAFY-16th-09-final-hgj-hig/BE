package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

/**
 * 구간 세율(TIERED)의 기준 금액을 모으는 범위
 */
public enum TierScope {
    TRAVELER,  // 여행자의 모든 품목을 누적
    UNIT       // 물품 1개마다 처음 구간부터 (예: 고가 가방 1개 가격이 기준 금액을 넘는 부분만 45%)
}
