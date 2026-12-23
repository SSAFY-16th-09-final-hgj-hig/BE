package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

/**
 * 신고 상황별 세금 조정
 *
 * @param code      조정 코드
 * @param order     적용 순서
 * @param scenarios 적용되는 신고 상황
 * @param type      조정 방식
 * @param baseRefs  기준 = 참조 세금 항목 합계. {@link #TOTAL} 은 모든 세금 항목 합계
 * @param rate      REDUCTION/SURCHARGE 비율
 * @param cap       조정 금액 상한 (세금 통화, 없으면 null)
 * @param threshold WAIVE_BELOW 기준 금액 (세금 통화)
 * @param stage     적용 시점 (기본은 모든 세금을 계산한 뒤)
 */
public record TaxAdjustment(
    String code,
    int order,
    Set<DeclarationScenario> scenarios,
    AdjustmentType type,
    List<String> baseRefs,
    BigDecimal rate,
    BigDecimal cap,
    BigDecimal threshold,
    AdjustmentStage stage
) {

    public static final String TOTAL = "TOTAL";

    public TaxAdjustment {
        scenarios = scenarios == null ? Set.of() : Set.copyOf(scenarios);
        baseRefs = baseRefs == null || baseRefs.isEmpty() ? List.of(TOTAL) : List.copyOf(baseRefs);
        stage = stage == null ? AdjustmentStage.AFTER_TAXES : stage;
    }

    public TaxAdjustment(String code, int order, Set<DeclarationScenario> scenarios, AdjustmentType type,
                         List<String> baseRefs, BigDecimal rate, BigDecimal cap, BigDecimal threshold) {
        this(code, order, scenarios, type, baseRefs, rate, cap, threshold, AdjustmentStage.AFTER_TAXES);
    }

    public TaxAdjustment withStage(AdjustmentStage value) {
        return new TaxAdjustment(code, order, scenarios, type, baseRefs, rate, cap, threshold, value);
    }
}
