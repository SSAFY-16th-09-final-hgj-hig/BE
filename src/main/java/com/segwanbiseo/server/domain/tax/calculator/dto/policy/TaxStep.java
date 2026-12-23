package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

import java.math.BigDecimal;
import java.util.List;

/**
 * 세금 단계. component 는 결과에 남는 세금 항목 이름(예: CUSTOMS, LIQUOR_TAX, VAT)이다.
 * 같은 component 에 단계가 여러 개면 품목에 맞는 단계 중 선택자가 가장 구체적인 하나만 쓴다.
 *
 * @param component     세금 항목 이름
 * @param order         계산 순서 (앞 단계 결과를 기준 금액으로 쓰려면 더 뒤여야 한다)
 * @param selector      적용 품목
 * @param type          계산 방식
 * @param baseRefs      기준 금액 = 참조 항목의 합. {@link #BASE} 는 과세 대상 금액
 * @param rate          RATE 세율
 * @param tiers         TIERED 구간
 * @param tierScope     TIERED 기준 금액을 모으는 범위 (기본은 여행자 전체 누적)
 * @param amountPerUnit PER_UNIT 단위당 금액 (세금 통화)
 * @param unitBasis     PER_UNIT 측정값 종류
 * @param perQuantity   PER_UNIT 측정 단위 크기 (예: 리터당이면 VOLUME_ML 에 1000)
 * @param maxUnitValue  이 단계를 쓸 수 있는 물품 1개 가격의 상한 (세금 통화, 이하). 넘으면 계산하지 않고 판정 불가로 남긴다
 *                      (예: 한국 간이세율은 1개 1,000만 원까지). 없으면 null
 */
public record TaxStep(
    String component,
    int order,
    ItemSelector selector,
    TaxStepType type,
    List<String> baseRefs,
    BigDecimal rate,
    List<TaxTier> tiers,
    TierScope tierScope,
    BigDecimal amountPerUnit,
    MeasureBasis unitBasis,
    BigDecimal perQuantity,
    BigDecimal maxUnitValue
) {

    public static final String BASE = "BASE";

    public TaxStep {
        baseRefs = baseRefs == null || baseRefs.isEmpty() ? List.of(BASE) : List.copyOf(baseRefs);
        tiers = tiers == null ? List.of() : List.copyOf(tiers);
        tierScope = tierScope == null ? TierScope.TRAVELER : tierScope;
    }

    public TaxStep(String component, int order, ItemSelector selector, TaxStepType type, List<String> baseRefs,
                   BigDecimal rate, List<TaxTier> tiers, TierScope tierScope, BigDecimal amountPerUnit,
                   MeasureBasis unitBasis, BigDecimal perQuantity) {
        this(component, order, selector, type, baseRefs, rate, tiers, tierScope, amountPerUnit, unitBasis,
            perQuantity, null);
    }

    public TaxStep withMaxUnitValue(BigDecimal value) {
        return new TaxStep(component, order, selector, type, baseRefs, rate, tiers, tierScope, amountPerUnit,
            unitBasis, perQuantity, value);
    }

    public static TaxStep rate(String component, int order, ItemSelector selector, BigDecimal rate,
                               String... baseRefs) {
        return new TaxStep(component, order, selector, TaxStepType.RATE, List.of(baseRefs), rate,
            null, null, null, null, null);
    }

    public static TaxStep tiered(String component, int order, ItemSelector selector, List<TaxTier> tiers) {
        return new TaxStep(component, order, selector, TaxStepType.TIERED, null, null, tiers,
            TierScope.TRAVELER, null, null, null);
    }

    /**
     * 물품 1개마다 처음 구간부터 계산하는 구간 세율
     */
    public static TaxStep tieredPerUnit(String component, int order, ItemSelector selector, List<TaxTier> tiers) {
        return new TaxStep(component, order, selector, TaxStepType.TIERED, null, null, tiers,
            TierScope.UNIT, null, null, null);
    }

    public static TaxStep perUnit(String component, int order, ItemSelector selector,
                                  BigDecimal amountPerUnit, MeasureBasis basis, BigDecimal perQuantity) {
        return new TaxStep(component, order, selector, TaxStepType.PER_UNIT, null, null, null, null,
            amountPerUnit, basis, perQuantity);
    }
}
