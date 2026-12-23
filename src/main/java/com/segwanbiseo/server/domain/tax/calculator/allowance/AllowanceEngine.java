package com.segwanbiseo.server.domain.tax.calculator.allowance;

import com.segwanbiseo.server.domain.tax.calculator.allocation.AllocationUnit;
import com.segwanbiseo.server.domain.tax.calculator.allocation.LimitMeasure;
import com.segwanbiseo.server.domain.tax.calculator.allocation.MatchResult;
import com.segwanbiseo.server.domain.tax.calculator.allocation.SelectorMatcher;
import com.segwanbiseo.server.domain.tax.calculator.condition.ConditionEvaluators;
import com.segwanbiseo.server.domain.tax.calculator.condition.ConditionResult;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TravelerConditions;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AggregationScope;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Disposition;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxationMode;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.BucketUsage;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.LimitUsage;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleEvaluation;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleStatus;
import com.segwanbiseo.server.domain.tax.calculator.support.Decimals;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 한도 규칙을 순서대로 적용해 물품마다 면세 몫과 과세 몫을 정한다 (FN-21).
 *
 * 규칙 하나의 처리 순서
 * 1. 아직 정해지지 않은 몫이 있는 물품 중 선택자에 해당하는 물품을 고른다.
 * 2. 여행자가 적용 조건을 만족하지 않으면 고른 물품을 onIneligible 로 넘긴다 (INELIGIBLE).
 *    조건에 필요한 입력이 없으면 만족한다고 가정해 계속 계산하고 판정 불가로 표시한다.
 * 3. 측정할 수 없는 물품(예: 용량 미입력)은 면세하지 않고 onExcess 로 넘기며, 판정 불가로 표시한다.
 * 4. 집계 범위별로 사용량을 합해 모든 한도 이내면 전부 면세, 아니면 과세 방식 전략에 맡긴다.
 * 5. 면세되지 않은 몫은 onExcess 에 따라 과세하거나 다음 규칙으로 넘긴다.
 * 하나만 쓸 수 있는 규칙 묶음(exclusiveGroup)은 시험 적용해 가장 유리한 규칙만 면세에 쓰고,
 * 나머지 규칙의 물품은 2와 같은 방식으로 onExcess 에 따라 넘긴다 (NOT_SELECTED).
 * 전략이 계산 종료를 알리면(ALL_FULL) 남은 규칙은 적용하지 않고 ALL_FULL_TRIGGERED 경고를 남긴다.
 * 모든 규칙을 적용한 뒤에도 남은 몫은 과세한다 (해당하는 면세 규칙이 없는 물품).
 */
public class AllowanceEngine {

    private static final String ALL_BUCKET = "ALL";

    private final Map<TaxationMode, ExceedStrategy> strategies = new EnumMap<>(TaxationMode.class);
    private final ConditionEvaluators conditions;

    public AllowanceEngine(List<ExceedStrategy> strategies, ConditionEvaluators conditions) {
        strategies.forEach(strategy -> this.strategies.put(strategy.mode(), strategy));
        this.conditions = conditions;
    }

    public Set<TaxationMode> supportedModes() {
        return strategies.keySet();
    }

    public List<RuleEvaluation> evaluate(PolicySnapshot policy, TravelerConditions traveler,
                                         List<AllocationUnit> units, Comparator<AllocationUnit> deductionOrder,
                                         Set<String> warnings) {
        List<AllowanceRule> rules = policy.allowanceRules().stream()
            .sorted(Comparator.comparingInt(AllowanceRule::order).thenComparing(AllowanceRule::code))
            .toList();
        List<RuleEvaluation> evaluations = new ArrayList<>();
        Set<String> handledGroups = new HashSet<>();
        for (AllowanceRule rule : rules) {
            if (rule.exclusiveGroup() != null) {
                if (handledGroups.add(rule.exclusiveGroup())) {
                    List<AllowanceRule> group = rules.stream()
                        .filter(other -> rule.exclusiveGroup().equals(other.exclusiveGroup())).toList();
                    evaluations.addAll(evaluateExclusive(group, policy, traveler, units, deductionOrder));
                }
                continue;
            }
            RuleOutcome outcome = evaluateRule(rule, policy, traveler, units, deductionOrder);
            evaluations.add(outcome.evaluation());
            if (outcome.terminated()) {
                warnings.add("ALL_FULL_TRIGGERED:" + rule.code());
                break;
            }
        }
        units.stream().filter(AllocationUnit::inPool).forEach(AllocationUnit::taxRemaining);
        return evaluations;
    }

    /**
     * 묶음의 규칙을 하나씩 시험 적용해 면세로 줄어드는 세금이 가장 큰 규칙만 실제로 적용한다.
     */
    private List<RuleEvaluation> evaluateExclusive(List<AllowanceRule> group, PolicySnapshot policy,
                                                   TravelerConditions traveler, List<AllocationUnit> units,
                                                   Comparator<AllocationUnit> deductionOrder) {
        List<ExclusiveTrial> trials = new ArrayList<>();
        for (AllowanceRule rule : group) {
            trials.add(ExclusiveTrial.run(rule, units,
                () -> evaluateRule(rule, policy, traveler, units, deductionOrder).evaluation()));
        }
        ExclusiveTrial selected = trials.stream().filter(ExclusiveTrial::applicable)
            .max(ExclusiveTrial.BY_BENEFIT).orElse(null);

        // 고른 규칙을 먼저 적용해, 다른 규칙과 품목이 겹쳐도 면세할 물품이 먼저 과세로 넘어가지 않게 한다
        RuleEvaluation selectedEvaluation = selected == null ? null
            : evaluateRule(selected.rule(), policy, traveler, units, deductionOrder).evaluation();
        List<RuleEvaluation> evaluations = new ArrayList<>();
        for (ExclusiveTrial trial : trials) {
            AllowanceRule rule = trial.rule();
            if (trial == selected) {
                evaluations.add(selectedEvaluation);
                continue;
            }
            if (!trial.applicable()) {
                evaluations.add(evaluateRule(rule, policy, traveler, units, deductionOrder).evaluation());
                continue;
            }
            units.stream().filter(AllocationUnit::inPool)
                .filter(unit -> SelectorMatcher.match(rule.selector(), unit.item()) == MatchResult.MATCH)
                .forEach(unit -> dispose(unit, rule.onExcess()));
            evaluations.add(evaluation(rule, RuleStatus.NOT_SELECTED,
                trial.evaluation().missingInputs(), trial.evaluation().buckets(), false));
        }
        return evaluations;
    }

    private RuleOutcome evaluateRule(AllowanceRule rule, PolicySnapshot policy, TravelerConditions traveler,
                                        List<AllocationUnit> units, Comparator<AllocationUnit> deductionOrder) {
        Set<String> missing = new LinkedHashSet<>();
        List<LimitMeasure> limits = rule.limits().stream().map(LimitMeasure::of).toList();

        List<AllocationUnit> matched = new ArrayList<>();
        for (AllocationUnit unit : units) {
            if (!unit.inPool()) {
                continue;
            }
            MatchResult match = SelectorMatcher.match(rule.selector(), unit.item());
            if (match == MatchResult.MATCH) {
                matched.add(unit);
            } else if (match == MatchResult.UNKNOWN) {
                missing.add(SelectorMatcher.MISSING_ALCOHOL_PERCENT);
            }
        }
        if (matched.isEmpty()) {
            List<BucketUsage> buckets = isWholeScope(rule.scope())
                ? List.of(usage(ALL_BUCKET, List.of(), limits, rule)) : List.of();
            return RuleOutcome.of(evaluation(rule, RuleStatus.NO_ITEMS, missing, buckets, false));
        }

        Set<String> conditionMissing = new LinkedHashSet<>();
        ConditionResult eligibility = conditions.evaluateAll(rule.conditions(), traveler, policy, conditionMissing);
        if (eligibility == ConditionResult.FALSE) {
            matched.forEach(unit -> dispose(unit, rule.onIneligible()));
            return RuleOutcome.of(new RuleEvaluation(rule.code(), RuleStatus.INELIGIBLE, RuleStatus.INELIGIBLE,
                Set.copyOf(missing), List.of(), false));
        }
        missing.addAll(conditionMissing);

        List<AllocationUnit> measurable = new ArrayList<>();
        for (AllocationUnit unit : matched) {
            String missingInput = limits.stream()
                .filter(limit -> limit.measureOne(unit) == null)
                .map(limit -> limit.missingInput(unit))
                .findFirst()
                .orElse(null);
            if (missingInput == null) {
                measurable.add(unit);
            } else {
                missing.add(missingInput);
                dispose(unit, rule.onExcess());
            }
        }

        Map<String, List<AllocationUnit>> buckets = bucket(measurable, rule.scope());
        if (buckets.isEmpty() && isWholeScope(rule.scope())) {
            buckets.put(ALL_BUCKET, List.of());
        }
        List<BucketUsage> usages = new ArrayList<>();
        boolean exceeded = false;
        boolean approximate = false;
        boolean terminated = false;
        ExceedStrategy strategy = strategies.get(rule.mode());
        for (Map.Entry<String, List<AllocationUnit>> bucket : buckets.entrySet()) {
            BucketUsage usage = usage(bucket.getKey(), bucket.getValue(), limits, rule);
            usages.add(usage);
            if (!usage.exceeded()) {
                bucket.getValue().forEach(unit -> unit.exemptAll(rule.code()));
                continue;
            }
            exceeded = true;
            ExceedOutcome outcome = strategy.apply(
                new ExceedContext(rule, bucket.getValue(), limits, deductionOrder, units));
            approximate |= outcome.approximate();
            if (outcome.terminate()) {
                terminated = true;
                break;
            }
            bucket.getValue().stream().filter(AllocationUnit::inPool)
                .forEach(unit -> dispose(unit, rule.onExcess()));
        }
        RuleStatus computed = exceeded ? RuleStatus.EXCEEDED : RuleStatus.WITHIN;
        return new RuleOutcome(evaluation(rule, computed, missing, usages, approximate), terminated);
    }

    /**
     * 부족한 입력이 있으면 판정 불가. 이때 assumedStatus 에 입력 없이 계산한 결과를 남긴다.
     */
    private RuleEvaluation evaluation(AllowanceRule rule, RuleStatus computed, Set<String> missing,
                                      List<BucketUsage> buckets, boolean approximate) {
        RuleStatus status = missing.isEmpty() ? computed : RuleStatus.INDETERMINATE;
        return new RuleEvaluation(rule.code(), status, computed, Set.copyOf(missing), List.copyOf(buckets),
            approximate);
    }

    private Map<String, List<AllocationUnit>> bucket(List<AllocationUnit> units, AggregationScope scope) {
        Map<String, List<AllocationUnit>> buckets = new LinkedHashMap<>();
        for (AllocationUnit unit : units) {
            String key = switch (scope) {
                case UNIT -> unit.key();
                case LINE -> "item:" + unit.item().itemId();
                case ITEM_GROUP -> unit.item().groupKey() == null
                    ? "item:" + unit.item().itemId() : "group:" + unit.item().groupKey();
                case SELECTOR, ALL -> ALL_BUCKET;
            };
            buckets.computeIfAbsent(key, ignored -> new ArrayList<>()).add(unit);
        }
        return buckets;
    }

    private BucketUsage usage(String key, List<AllocationUnit> units, List<LimitMeasure> limits,
                              AllowanceRule rule) {
        List<LimitUsage> usages = new ArrayList<>();
        boolean exceeded = false;
        for (LimitMeasure limit : limits) {
            BigDecimal used = BigDecimal.ZERO;
            for (AllocationUnit unit : units) {
                used = used.add(limit.measureOne(unit).multiply(unit.pool()));
            }
            boolean over = !rule.comparison().within(used, limit.base());
            exceeded |= over;
            BigDecimal remaining = Decimals.max(limit.base().subtract(used), BigDecimal.ZERO);
            BigDecimal rate = limit.base().signum() == 0 ? null
                : used.divide(limit.base(), 4, RoundingMode.HALF_UP);
            usages.add(new LimitUsage(limit.limit().unit(), limit.limit().dimension(), limit.base(),
                Decimals.report(used), Decimals.report(remaining), rate, over));
        }
        return new BucketUsage(key, usages, exceeded);
    }

    private static boolean isWholeScope(AggregationScope scope) {
        return scope == AggregationScope.SELECTOR || scope == AggregationScope.ALL;
    }

    private static void dispose(AllocationUnit unit, Disposition disposition) {
        if (disposition == Disposition.TAXABLE) {
            unit.taxRemaining();
        }
    }

    private record RuleOutcome(RuleEvaluation evaluation, boolean terminated) {

        static RuleOutcome of(RuleEvaluation evaluation) {
            return new RuleOutcome(evaluation, false);
        }
    }
}
