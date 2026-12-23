package com.segwanbiseo.server.domain.tax.calculator.tax;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AdjustmentStage;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AdjustmentType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeclarationScenario;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RoundingRule;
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
 * 신고 상황마다 조정을 순서대로 적용하고, 마지막에 절사 규칙을 적용한다.
 *
 * - 다음 세금 계산 전에 적용하는 감면(BEFORE_NEXT_TAXES)은 {@link StagedReductionEngine} 이 이미 반영했다.
 *   여기서는 그 결과를 기준으로 나머지 조정을 적용한다.
 * - 감면·가산의 기준 금액은 세금 항목 합계로 계산한다 (조정끼리 서로의 결과를 기준으로 쓰지 않는다).
 *   예) 미신고 가산은 가산 전 전체 세액 기준
 * - 조정 후 세액은 0 아래로 내려가지 않는다. 나눗셈 끝자리 오차를 걷어낸 뒤 절사한 값이 예상 세액이다.
 * - 소액 미징수(WAIVE_BELOW)는 맨 마지막에 예상 세액으로 판정한다. 감면 전 금액으로 판정하면
 *   감면 후 기준에 못 미치는 세금을 걷는다고 잘못 안내한다.
 */
public class AdjustmentEngine {

    private final Map<AdjustmentType, AdjustmentStrategy> strategies = new EnumMap<>(AdjustmentType.class);

    public AdjustmentEngine(List<AdjustmentStrategy> strategies) {
        strategies.forEach(strategy -> this.strategies.put(strategy.type(), strategy));
    }

    public Set<AdjustmentType> supportedTypes() {
        return strategies.keySet();
    }

    /**
     * @param before     조정 전 세금 항목별 합계
     * @param components 다음 세금 계산 전에 적용한 감면까지 반영한 결과
     */
    public ScenarioTax apply(PolicySnapshot policy, Map<String, BigDecimal> before, ScenarioComponents components,
                             DeclarationScenario scenario) {
        BigDecimal taxed = sum(components.totals());
        List<AppliedAdjustment> applied = new ArrayList<>(components.applied());
        List<TaxAdjustment> adjustments = policy.adjustments().stream()
            .filter(adjustment -> adjustment.scenarios().contains(scenario))
            .filter(adjustment -> adjustment.stage() == AdjustmentStage.AFTER_TAXES)
            .sorted(Comparator.comparingInt(TaxAdjustment::order))
            .toList();

        BigDecimal unrounded = taxed;
        for (TaxAdjustment adjustment : adjustments) {
            if (adjustment.type() != AdjustmentType.WAIVE_BELOW) {
                unrounded = unrounded.add(adjust(adjustment, components.totals(), taxed, applied));
            }
        }
        unrounded = Decimals.max(unrounded, BigDecimal.ZERO);
        BigDecimal estimated = round(policy.rounding(), unrounded);

        BigDecimal payable = estimated;
        for (TaxAdjustment adjustment : adjustments) {
            if (adjustment.type() == AdjustmentType.WAIVE_BELOW) {
                payable = payable.add(adjust(adjustment, components.totals(), payable, applied));
            }
        }
        payable = round(policy.rounding(), Decimals.max(payable, BigDecimal.ZERO));

        return new ScenarioTax(scenario, report(before), report(components.totals()), Decimals.report(sum(before)),
            applied, Decimals.report(unrounded), estimated, payable);
    }

    private BigDecimal adjust(TaxAdjustment adjustment, Map<String, BigDecimal> components, BigDecimal total,
                              List<AppliedAdjustment> applied) {
        BigDecimal base = BigDecimal.ZERO;
        for (String ref : adjustment.baseRefs()) {
            base = base.add(TaxAdjustment.TOTAL.equals(ref) ? total : components.getOrDefault(ref, BigDecimal.ZERO));
        }
        BigDecimal amount = strategies.get(adjustment.type()).amount(adjustment, base);
        applied.add(new AppliedAdjustment(adjustment.code(), adjustment.type(), Decimals.report(base),
            Decimals.report(amount)));
        return amount;
    }

    private static BigDecimal round(RoundingRule rounding, BigDecimal amount) {
        return rounding.apply(Decimals.removeNoise(amount, rounding.scale()));
    }

    private static BigDecimal sum(Map<String, BigDecimal> components) {
        return components.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static Map<String, BigDecimal> report(Map<String, BigDecimal> components) {
        Map<String, BigDecimal> reported = new LinkedHashMap<>();
        components.forEach((key, value) -> reported.put(key, Decimals.report(value)));
        return reported;
    }
}
