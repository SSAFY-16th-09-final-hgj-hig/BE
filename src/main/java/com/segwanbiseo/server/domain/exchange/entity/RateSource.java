package com.segwanbiseo.server.domain.exchange.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 환율 출처. 각 출처는 한 관할의 세관 공식 환율이며, 그 관할 계산에서는 공식 환율로, 다른 관할 계산에서는 참고용으로 쓴다.
 * 출처를 추가하려면 여기에 값을 더하고 수집기(ExchangeRateProvider) 구현을 추가한다.
 *
 * <p>pivotCurrency: 이 출처가 모든 환율을 표시하는 기준 통화. 두 외화 사이는 기준 통화를 거쳐 교차 환산한다.
 */
@Getter
@RequiredArgsConstructor
public enum RateSource {

    KCS("KR", "KRW", "관세청 과세환율 (주간)");

    private final String jurisdictionCode;
    private final String pivotCurrency;
    private final String description;

    public boolean isOfficialFor(String jurisdictionCode) {
        return this.jurisdictionCode.equals(jurisdictionCode);
    }
}
