package com.segwanbiseo.server.domain.tax.calculator.dto.input;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import java.util.List;

/**
 * 계산 요청
 *
 * @param policy          승인된 관할 정책
 * @param traveler        여행자 조건
 * @param items           품목 행
 * @param selfRecipientId 본인 수취자 ID (분배 끝전을 받는다)
 */
public record CalculationRequest(
    PolicySnapshot policy,
    TravelerConditions traveler,
    List<TaxableItem> items,
    Long selfRecipientId
) {

    public CalculationRequest {
        traveler = traveler == null ? TravelerConditions.unknown() : traveler;
        items = items == null ? List.of() : List.copyOf(items);
    }
}
