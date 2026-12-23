package com.segwanbiseo.server.domain.tax.calculator.tax;

import com.segwanbiseo.server.domain.tax.calculator.allocation.MatchResult;
import com.segwanbiseo.server.domain.tax.calculator.allocation.SelectorMatcher;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ItemSelector;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RoundingRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RoundingUnit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStepType;
import com.segwanbiseo.server.domain.tax.calculator.support.Decimals;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/**
 * 세금 단계를 순서대로 실행해 품목 행의 세금 항목을 계산한다 (FN-22).
 *
 * - 각 단계의 기준 금액은 baseRefs 의 합이다. BASE 는 과세 대상 금액, 그 밖에는 앞 단계 세금 항목이다.
 *   예) 관세 = BASE x 30%, 주세 = (BASE + 관세) x 72%, 교육세 = 주세 x 30%
 * - 같은 세금 항목에 단계가 여러 개면 품목에 해당하는 단계 중 선택자가 가장 구체적인 하나만 쓴다.
 *   예) 간이세율 SIMPLE: 일반 15%, 의류(taxClass=CLOTHING) 18% -> 의류는 18% 단계만 적용
 * - 절사 단위가 COMPONENT 면 항목마다 절사하고, 다음 단계는 절사한 금액을 기준으로 쓴다.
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

    /**
     * 절사와 감면 없이 계산한다.
     */
    public LineTax compute(List<List<TaxStep>> components, TaxBase base, StepContext context) {
        return compute(components, base, context, null, Map.of());
    }

    /**
     * @param rounding   절사 규칙. null 이거나 단위가 TOTAL 이면 항목을 절사하지 않는다
     * @param reductions 세금 항목별 감면액. 절사 전 금액에서 빼고, 줄어든 금액이 다음 단계의 기준이 된다
     */
    public LineTax compute(List<List<TaxStep>> components, TaxBase base, StepContext context, RoundingRule rounding,
                           Map<String, BigDecimal> reductions) {
        Map<String, BigDecimal> amounts = new LinkedHashMap<>();
        Set<String> missing = new LinkedHashSet<>();
        Set<String> overLimit = new LinkedHashSet<>();
        if (base.isEmpty()) {
            return new LineTax(amounts, false, missing, overLimit);
        }
        boolean applied = false;
        for (List<TaxStep> candidates : components) {
            TaxStep step = select(candidates, base);
            if (step == null) {
                continue;
            }
            applied = true;
            if (exceedsMaxUnitValue(step, base.item())) {
                overLimit.add(step.component());
                continue;
            }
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
            BigDecimal reduced = Decimals.max(
                amount.subtract(reductions.getOrDefault(step.component(), BigDecimal.ZERO)), BigDecimal.ZERO);
            amounts.put(step.component(), roundComponent(reduced, rounding));
        }
        return new LineTax(amounts, !applied, missing, overLimit);
    }

    /**
     * 과세 대상에 실제로 적용되는 세금 단계 (항목마다 가장 구체적인 하나)
     */
    public List<TaxStep> applicableSteps(List<List<TaxStep>> components, TaxBase base) {
        return components.stream().map(candidates -> select(candidates, base)).filter(Objects::nonNull).toList();
    }

    /**
     * 공제 후 금액이 아니라 물품 1개의 전체 가격으로 판단한다
     */
    private static boolean exceedsMaxUnitValue(TaxStep step, TaxableItem item) {
        return step.maxUnitValue() != null && item.taxValue()
            .compareTo(step.maxUnitValue().multiply(BigDecimal.valueOf(item.quantity()))) > 0;
    }

    private static BigDecimal roundComponent(BigDecimal amount, RoundingRule rounding) {
        if (rounding == null || rounding.unit() != RoundingUnit.COMPONENT) {
            return amount;
        }
        return rounding.apply(Decimals.removeNoise(amount, rounding.scale()));
    }

    /**
     * 조건이 더 많은 선택자, 조건 수가 같으면 품목에 더 가까운 분류를 가리키는 선택자 (위스키에는 증류주보다 위스키 세율)
     */
    private static boolean moreSpecific(ItemSelector candidate, ItemSelector selected, TaxableItem item) {
        int compared = Integer.compare(candidate.specificity(), selected.specificity());
        return compared > 0 || (compared == 0 && SelectorMatcher.subcategoryDistance(candidate, item)
            < SelectorMatcher.subcategoryDistance(selected, item));
    }

    private static TaxStep select(List<TaxStep> candidates, TaxBase base) {
        TaxStep selected = null;
        for (TaxStep step : candidates) {
            if (SelectorMatcher.match(step.selector(), base.item()) != MatchResult.MATCH) {
                continue;
            }
            if (selected == null || moreSpecific(step.selector(), selected.selector(), base.item())) {
                selected = step;
            }
        }
        return selected;
    }
}
