package com.segwanbiseo.server.domain.tax.calculator.tax;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AdjustmentType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeclarationScenario;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxAdjustment;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.AppliedAdjustment;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ScenarioTax;
import com.segwanbiseo.server.domain.tax.calculator.support.Decimals;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 신고 상황마다 조정을 순서대로 적용하고, 마지막에 절사 규칙을 한 번만 적용한다.
 *
 * - 조정의 기준 금액은 조정 전 세금 항목 합계로 계산한다 (조정끼리 서로의 결과를 기준으로 쓰지 않는다).
 *   예) 자진신고 감면은 관세 기준, 미신고 가산은 조정 전 전체 세액 기준
 * - 조정 후 세액은 0 아래로 내려가지 않는다.
 * - 중간 계산은 절사하지 않는다. 나눗셈 끝자리 오차를 걷어낸 뒤 최종 세액에만 절사 규칙을 적용한다.
 */
public class AdjustmentEngine {

    private final Map<AdjustmentType, AdjustmentStrategy> strategies = new EnumMap<>(AdjustmentType.class);

    public AdjustmentEngine(List<AdjustmentStrategy> strategies) {
        strategies.forEach(strategy -> this.strategies.put(strategy.type(), strategy));
    }

    public Set<AdjustmentType> supportedTypes() {
        return strategies.keySet();
    }

    public ScenarioTax apply(PolicySnapshot policy, Map<String, BigDecimal> componentTotals,
                             DeclarationScenario scenario) {
        BigDecimal before = componentTotals.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        List<AppliedAdjustment> applied = new ArrayList<>();
        BigDecimal total = before;
        List<TaxAdjustment> adjustments = policy.adjustments().stream()
            .filter(adjustment -> adjustment.scenarios().contains(scenario))
            .sorted(Comparator.comparingInt(TaxAdjustment::order))
            .toList();
        for (TaxAdjustment adjustment : adjustments) {
            BigDecimal base = BigDecimal.ZERO;
            for (String ref : adjustment.baseRefs()) {
                base = base.add(TaxAdjustment.TOTAL.equals(ref)
                    ? before : componentTotals.getOrDefault(ref, BigDecimal.ZERO));
            }
            BigDecimal amount = strategies.get(adjustment.type()).amount(adjustment, base);
            applied.add(new AppliedAdjustment(adjustment.code(), adjustment.type(), Decimals.report(base),
                Decimals.report(amount)));
            total = total.add(amount);
        }
        total = Decimals.max(total, BigDecimal.ZERO);
        BigDecimal rounded = policy.rounding().apply(Decimals.removeNoise(total, policy.rounding().scale()));
        Map<String, BigDecimal> reported = new LinkedHashMap<>();
        componentTotals.forEach((key, value) -> reported.put(key, Decimals.report(value)));
        return new ScenarioTax(scenario, reported, Decimals.report(before), applied, Decimals.report(total),
            rounded);
    }
}
