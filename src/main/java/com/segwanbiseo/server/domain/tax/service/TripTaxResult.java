package com.segwanbiseo.server.domain.tax.service;

import com.segwanbiseo.server.domain.exchange.service.RateQuote;
import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.item.entity.PurchaseItem;
import com.segwanbiseo.server.domain.policy.entity.CoverageLevel;
import com.segwanbiseo.server.domain.tax.dto.response.CalculationBasisResponse.JurisdictionResponse;
import com.segwanbiseo.server.domain.tax.dto.response.PolicyResponse;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.CalculationResult;
import com.segwanbiseo.server.domain.tax.dto.response.CalculationStatus;
import com.segwanbiseo.server.domain.tax.dto.response.ExcludedItemResponse;
import com.segwanbiseo.server.domain.trip.service.TripEntry;
import java.util.List;
import java.util.Map;
import lombok.Builder;

/**
 * 여행 1건을 계산한 결과와 그 근거. status 가 AVAILABLE 이 아니면 정책과 계산 결과가 없다.
 *
 * @param purchases 계산에 넣은 품목 (id 기준)
 * @param taxables  계산 엔진에 넣은 값
 * @param excluded  계산에서 뺀 품목
 * @param quotes    환산에 쓴 환율
 */
@Builder
public record TripTaxResult(
    CalculationStatus status,
    TripEntry entry,
    JurisdictionResponse jurisdiction,
    Map<ItemCategory, CoverageLevel> coverages,
    PolicyResponse policyInfo,
    PolicySnapshot policy,
    Map<Long, PurchaseItem> purchases,
    List<TaxableItem> taxables,
    List<ExcludedItemResponse> excluded,
    List<RateQuote> quotes,
    CalculationResult calculation
) {

    /**
     * 본인 수취자가 아직 없을 때 엔진에 넣는 ID. 조회 API 가 수취자를 만들지 않게 한다.
     */
    static final Long NO_SELF_RECIPIENT = 0L;

    public TripTaxResult {
        coverages = coverages == null ? Map.of() : coverages;
        purchases = purchases == null ? Map.of() : purchases;
        taxables = taxables == null ? List.of() : taxables;
        excluded = excluded == null ? List.of() : excluded;
        quotes = quotes == null ? List.of() : quotes;
    }

    public boolean available() {
        return status == CalculationStatus.AVAILABLE;
    }
}
