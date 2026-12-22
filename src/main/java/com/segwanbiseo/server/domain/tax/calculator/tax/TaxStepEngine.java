package com.segwanbiseo.server.domain.tax.calculator.tax;

import com.segwanbiseo.server.domain.tax.calculator.allocation.MatchResult;
import com.segwanbiseo.server.domain.tax.calculator.allocation.SelectorMatcher;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStepType;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * 세금 단계를 순서대로 실행해 품목 행의 세금 항목을 계산한다 (FN-22).
 *
 * - 각 단계의 기준 금액은 baseRefs 의 합이다. BASE 는 과세 대상 금액, 그 밖에는 앞 단계 세금 항목이다.
 *   예) 관세 = BASE x 30%, 주세 = (BASE + 관세) x 72%, 교육세 = 주세 x 30%
 * - 같은 세금 항목에 단계가 여러 개면 품목에 해당하는 단계 중 선택자가 가장 구체적인 하나만 쓴다.
 *   예) 간이세율 SIMPLE: 일반 15%, 의류(taxClass=CLOTHING) 18% -> 의류는 18% 단계만 적용
 */
public class TaxStepEngine {

    private final Map<TaxStepType, TaxStepStrategy> strategies = new EnumMap<>(TaxStepType.class);

    public TaxStepEngine(List<TaxStepStrategy> strategies) {
        strategies.forEach(strategy -> this.strategies.put(strategy.type(), strategy));
    }

    public Set<TaxStepType> supportedTypes() {
        return strategies.keySet();
    }

    /**
     * 세금 항목별 단계 묶음을 계산 순서(항목의 가장 앞선 order)대로 정렬한다.
     */
    public static List<List<TaxStep>> componentsInOrder(List<TaxStep> steps) {
        Map<String, List<TaxStep>> byComponent = new LinkedHashMap<>();
        steps.stream()
            .sorted(Comparator.comparingInt(TaxStep::order))
            .forEach(step -> byComponent.computeIfAbsent(step.component(), ignored -> new ArrayList<>())
                .add(step));
        TreeMap<Integer, List<List<TaxStep>>> ordered = new TreeMap<>();
        byComponent.values().forEach(group -> ordered
            .computeIfAbsent(group.getFirst().order(), ignored -> new ArrayList<>()).add(group));
        return ordered.values().stream().flatMap(List::stream).toList();
    }

    public LineTax compute(List<List<TaxStep>> components, TaxBase base, StepContext context) {
        Map<String, BigDecimal> amounts = new LinkedHashMap<>();
        Set<String> missing = new LinkedHashSet<>();
        if (base.isEmpty()) {
            return new LineTax(amounts, false, missing);
        }
        boolean applied = false;
        for (List<TaxStep> candidates : components) {
            TaxStep step = select(candidates, base);
            if (step == null) {
                continue;
            }
            applied = true;
            BigDecimal stepBase = BigDecimal.ZERO;
            for (String ref : step.baseRefs()) {
                stepBase = stepBase.add(TaxStep.BASE.equals(ref)
                    ? base.taxableValue() : amounts.getOrDefault(ref, BigDecimal.ZERO));
            }
            BigDecimal amount = strategies.get(step.type()).compute(step, stepBase, base, context);
            if (amount == null) {
                missing.add(step.component());
                continue;
            }
            amounts.put(step.component(), amount);
        }
        return new LineTax(amounts, !applied, missing);
    }

    private static TaxStep select(List<TaxStep> candidates, TaxBase base) {
        TaxStep selected = null;
        for (TaxStep step : candidates) {
            if (SelectorMatcher.match(step.selector(), base.item()) != MatchResult.MATCH) {
                continue;
            }
            if (selected == null || step.selector().specificity() > selected.selector().specificity()) {
                selected = step;
            }
        }
        return selected;
    }
}
