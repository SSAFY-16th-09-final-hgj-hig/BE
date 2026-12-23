package com.segwanbiseo.server.domain.tax.calculator;

import com.segwanbiseo.server.domain.tax.calculator.allocation.AllocationUnit;
import com.segwanbiseo.server.domain.tax.calculator.allocation.RateSlice;
import com.segwanbiseo.server.domain.tax.calculator.allowance.AllFullStrategy;
import com.segwanbiseo.server.domain.tax.calculator.allowance.AllowanceEngine;
import com.segwanbiseo.server.domain.tax.calculator.allowance.CategoryFullStrategy;
import com.segwanbiseo.server.domain.tax.calculator.allowance.ExceedStrategy;
import com.segwanbiseo.server.domain.tax.calculator.allowance.ExcessOnlyStrategy;
import com.segwanbiseo.server.domain.tax.calculator.allowance.ItemSelectionStrategy;
import com.segwanbiseo.server.domain.tax.calculator.condition.ConditionEvaluator;
import com.segwanbiseo.server.domain.tax.calculator.condition.ConditionEvaluators;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.CalculationRequest;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AdjustmentStage;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeclarationScenario;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeductionOrder;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.MeasureBasis;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RoundingUnit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxAdjustment;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxTier;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TierScope;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.CalculationResult;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ItemAssessment;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleEvaluation;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleStatus;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ScenarioSplit;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ScenarioTax;
import com.segwanbiseo.server.domain.tax.calculator.split.TaxSplitter;
import com.segwanbiseo.server.domain.tax.calculator.support.Decimals;
import com.segwanbiseo.server.domain.tax.calculator.tax.AdjustmentEngine;
import com.segwanbiseo.server.domain.tax.calculator.tax.AdjustmentStrategy;
import com.segwanbiseo.server.domain.tax.calculator.tax.LineTax;
import com.segwanbiseo.server.domain.tax.calculator.tax.PerUnitStepStrategy;
import com.segwanbiseo.server.domain.tax.calculator.tax.RateStepStrategy;
import com.segwanbiseo.server.domain.tax.calculator.tax.ReductionAdjustmentStrategy;
import com.segwanbiseo.server.domain.tax.calculator.tax.ScenarioComponents;
import com.segwanbiseo.server.domain.tax.calculator.tax.StagedReductionEngine;
import com.segwanbiseo.server.domain.tax.calculator.tax.StepContext;
import com.segwanbiseo.server.domain.tax.calculator.tax.SurchargeAdjustmentStrategy;
import com.segwanbiseo.server.domain.tax.calculator.tax.TaxBase;
import com.segwanbiseo.server.domain.tax.calculator.tax.TaxPortion;
import com.segwanbiseo.server.domain.tax.calculator.tax.TaxStepEngine;
import com.segwanbiseo.server.domain.tax.calculator.tax.TaxStepStrategy;
import com.segwanbiseo.server.domain.tax.calculator.tax.TieredStepStrategy;
import com.segwanbiseo.server.domain.tax.calculator.tax.WaiveBelowAdjustmentStrategy;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.stereotype.Component;

/**
 * 다국가 범용 면세 한도·예상 세액·수취자별 분배 계산기 (FN-21~23).
 *
 * DB·환율 조회 없이 입력(승인된 정책, 여행자 조건, 환산된 품목)만으로 계산하는 순수 계산기다.
 * 국가별 규칙은 모두 {@link PolicySnapshot} 데이터로 표현하고, 계산 방식은 전략으로 확장한다.
 *
 * 계산 순서
 * 1. 품목 행을 물품 1개 단위로 나누고, 물품마다 혼자 과세될 때의 세금을 구한다 (공제 배분 순서의 기준).
 * 2. 여행자 조건을 판정하며 한도 규칙을 순서대로 적용해 면세 몫과 과세 몫을 정한다.
 * 3. 품목 행을 공제 순서대로 처리하며 과세 몫에 세금 단계를 적용한다. 항목별 절사나 물품별 구간 세율을 쓰는
 *    정책이면 물품 1개씩, 아니면 품목 행 단위로 계산한다.
 * 4. 신고 상황별로 다음 세금 계산 전 감면을 반영해 세금을 다시 계산하고, 나머지 감면·가산과 절사,
 *    소액 미징수를 적용한다.
 * 5. 신고 상황별 최종 세액을 수취자별로 분배한다.
 */
@Component
public class TaxCalculator {

    private final AllowanceEngine allowanceEngine;
    private final TaxStepEngine stepEngine;
    private final StagedReductionEngine reductionEngine;
    private final AdjustmentEngine adjustmentEngine;
    private final TaxSplitter splitter = new TaxSplitter();
    private final PolicyValidator validator;

    public TaxCalculator(List<ExceedStrategy> exceedStrategies, List<ConditionEvaluator> conditionEvaluators,
                         List<TaxStepStrategy> stepStrategies, List<AdjustmentStrategy> adjustmentStrategies) {
        ConditionEvaluators conditions = new ConditionEvaluators(conditionEvaluators);
        this.allowanceEngine = new AllowanceEngine(exceedStrategies, conditions);
        this.stepEngine = new TaxStepEngine(stepStrategies);
        this.reductionEngine = new StagedReductionEngine(stepEngine);
        this.adjustmentEngine = new AdjustmentEngine(adjustmentStrategies);
        this.validator = new PolicyValidator(new EngineCapabilities(allowanceEngine.supportedModes(),
            conditions.supportedTypes(), stepEngine.supportedTypes(), adjustmentEngine.supportedTypes()));
    }

    /**
     * 기본 전략으로 만든 계산기 (스프링 없이 쓸 때)
     */
    public static TaxCalculator withDefaults() {
        return new TaxCalculator(
            List.of(new ExcessOnlyStrategy(), new ItemSelectionStrategy(), new CategoryFullStrategy(),
                new AllFullStrategy()),
            ConditionEvaluators.defaultEvaluators(),
            List.of(new RateStepStrategy(), new TieredStepStrategy(), new PerUnitStepStrategy()),
            List.of(new ReductionAdjustmentStrategy(), new SurchargeAdjustmentStrategy(),
                new WaiveBelowAdjustmentStrategy()));
    }

    public CalculationResult calculate(CalculationRequest request) {
        validator.validate(request);
        PolicySnapshot policy = request.policy();
        List<TaxableItem> items = request.items();

        List<List<TaxStep>> components = TaxStepEngine.componentsInOrder(policy.taxSteps());

        List<List<AllocationUnit>> unitsByLine = expand(items, components, policy);
        List<AllocationUnit> units = unitsByLine.stream().flatMap(List::stream).toList();
        Comparator<AllocationUnit> order = deductionOrder(policy.deductionOrder());
        Set<String> warnings = new LinkedHashSet<>();
        List<RuleEvaluation> evaluations = allowanceEngine.evaluate(policy, request.traveler(), units, order,
            warnings);

        // 구간 세율은 앞 행의 기준 금액을 누적하므로 행을 공제 순서대로 처리한다
        List<Integer> lineOrder = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            lineOrder.add(i);
        }
        lineOrder.sort(Comparator.comparing(i -> unitsByLine.get(i).getFirst(), order));

        boolean taxPerUnit = taxPerUnit(policy);
        List<TaxPortion> portions = new ArrayList<>();
        StepContext context = new StepContext();
        Map<Integer, LineTax> taxes = new LinkedHashMap<>();
        Map<String, BigDecimal> componentTotals = new LinkedHashMap<>();
        for (int index : lineOrder) {
            TaxableItem item = items.get(index);
            List<TaxPortion> linePortions = portions(index, item, unitsByLine.get(index), taxPerUnit);
            portions.addAll(linePortions);
            LineTax tax = LineTax.merge(linePortions.stream()
                .map(portion -> stepEngine.compute(components, portion.base(), context, policy.rounding(), Map.of()))
                .toList());
            taxes.put(index, tax);
            if (tax.noStep()) {
                warnings.add("NO_TAX_STEP:" + item.itemId());
            }
            tax.missing().forEach(component -> warnings.add("MISSING_MEASURE:" + component + ":" + item.itemId()));
            tax.overLimit().forEach(component ->
                warnings.add("OVER_RATE_LIMIT:" + component + ":" + item.itemId()));
            tax.components().forEach((key, value) -> componentTotals.merge(key, value, BigDecimal::add));
        }

        List<ItemAssessment> assessments = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            assessments.add(assess(items.get(i), unitsByLine.get(i), taxes.get(i), components));
        }

        List<ScenarioTax> scenarios = new ArrayList<>();
        List<ScenarioSplit> splits = new ArrayList<>();
        for (DeclarationScenario scenario : policy.scenarios()) {
            List<TaxAdjustment> stagedReductions = stagedReductions(policy, scenario);
            ScenarioComponents scenarioComponents = stagedReductions.isEmpty()
                ? new ScenarioComponents(componentTotals, List.of())
                : reductionEngine.apply(components, portions, policy.rounding(), stagedReductions);
            ScenarioTax scenarioTax = adjustmentEngine.apply(policy, componentTotals, scenarioComponents, scenario);
            scenarios.add(scenarioTax);
            if (request.selfRecipientId() != null) {
                splits.add(splitter.split(scenario, scenarioTax.total(), assessments, request.selfRecipientId(),
                    policy.rounding()));
            }
        }

        // ALL_FULL_TRIGGERED 는 확정된 결과에 대한 안내라 판정 불가로 보지 않는다
        boolean indeterminate = evaluations.stream().anyMatch(e -> e.status() == RuleStatus.INDETERMINATE)
            || warnings.stream().anyMatch(w -> w.startsWith("NO_TAX_STEP") || w.startsWith("MISSING_MEASURE")
                || w.startsWith("OVER_RATE_LIMIT"));
        List<Long> deductionOrder = lineOrder.stream().map(i -> items.get(i).itemId()).toList();
        return new CalculationResult(policy.jurisdictionCode(), policy.limitCurrency(), policy.taxCurrency(),
            evaluations, assessments, deductionOrder, scenarios, splits, Set.copyOf(warnings), indeterminate);
    }

    /**
     * 품목 행을 물품 1개 단위로 나누고, 물품 1개가 전부 과세될 때의 세금을 붙인다.
     */
    private List<List<AllocationUnit>> expand(List<TaxableItem> items, List<List<TaxStep>> components,
                                              PolicySnapshot policy) {
        List<List<AllocationUnit>> lines = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            TaxableItem item = items.get(i);
            List<AllocationUnit> units = new ArrayList<>();
            for (int k = 0; k < item.quantity(); k++) {
                units.add(new AllocationUnit(i, k, item));
            }
            AllocationUnit sample = units.getFirst();
            TaxBase whole = new TaxBase(item, sample.taxValue(), sample.measure(MeasureBasis.PIECE),
                sample.measure(MeasureBasis.VOLUME_ML), sample.measure(MeasureBasis.MASS_GRAM));
            BigDecimal standalone = stepEngine.compute(components, whole, new StepContext()).total();
            List<RateSlice> slices = policy.deductionOrder().ratePrioritized()
                ? rateSlices(components, whole) : List.of();
            units.forEach(unit -> {
                unit.assignStandaloneTax(standalone);
                unit.assignRateSlices(slices);
                unit.assignDeductFirst(item.arrivalDomestic()
                    && policy.deductionOrder() == DeductionOrder.DOMESTIC_THEN_HIGHEST_RATE);
            });
            lines.add(units);
        }
        return lines;
    }

    /**
     * 물품별 구간 세율이 걸치는 물품을 구간 경계에서 나누고, 조각마다 공제하면 줄어드는 세금의 비율을 구한다.
     * 나눌 필요가 없거나, 위 구간의 세율이 더 낮아 "비싼 조각부터 공제"가 성립하지 않으면 빈 목록을 돌려준다.
     */
    private List<RateSlice> rateSlices(List<List<TaxStep>> components, TaxBase whole) {
        BigDecimal value = whole.taxableValue();
        TreeSet<BigDecimal> bounds = new TreeSet<>(Comparator.reverseOrder());
        for (TaxStep step : stepEngine.applicableSteps(components, whole)) {
            if (step.tierScope() == TierScope.UNIT) {
                step.tiers().stream().map(TaxTier::upTo)
                    .filter(upTo -> upTo != null && upTo.compareTo(value) < 0)
                    .forEach(bounds::add);
            }
        }
        if (bounds.isEmpty()) {
            return List.of();
        }
        bounds.add(BigDecimal.ZERO);
        List<RateSlice> slices = new ArrayList<>();
        BigDecimal upper = value;
        BigDecimal upperTax = standaloneTax(components, whole, upper);
        for (BigDecimal lower : bounds) {
            BigDecimal lowerTax = standaloneTax(components, whole, lower);
            BigDecimal rate = Decimals.div(upperTax.subtract(lowerTax), upper.subtract(lower));
            if (!slices.isEmpty() && slices.getLast().rate().compareTo(rate) < 0) {
                return List.of();
            }
            BigDecimal end = lower.signum() == 0 ? BigDecimal.ONE
                : BigDecimal.ONE.subtract(Decimals.div(lower, value));
            slices.add(new RateSlice(slices.isEmpty() ? BigDecimal.ZERO : slices.getLast().end(), end, rate));
            upper = lower;
            upperTax = lowerTax;
        }
        return slices;
    }

    /**
     * 물품 1개 중 과세 대상 금액이 taxable 만큼 남았을 때의 세금
     */
    private BigDecimal standaloneTax(List<List<TaxStep>> components, TaxBase whole, BigDecimal taxable) {
        BigDecimal fraction = Decimals.div(taxable, whole.taxableValue());
        TaxBase base = new TaxBase(whole.item(), taxable, scaled(whole.pieces(), fraction),
            scaled(whole.volumeMl(), fraction), scaled(whole.massGram(), fraction));
        return stepEngine.compute(components, base, new StepContext()).total();
    }

    /**
     * 물품 1개마다 세금을 계산해야 결과가 정해지는 정책인지 (항목별 절사, 물품별 구간 세율)
     */
    private static boolean taxPerUnit(PolicySnapshot policy) {
        return policy.rounding().unit() == RoundingUnit.COMPONENT
            || policy.taxSteps().stream().anyMatch(step -> step.tierScope() == TierScope.UNIT);
    }

    private static List<TaxPortion> portions(int lineIndex, TaxableItem item, List<AllocationUnit> units,
                                             boolean perUnit) {
        if (!perUnit) {
            return List.of(new TaxPortion(lineIndex, taxableBase(item, units)));
        }
        return units.stream().map(unit -> new TaxPortion(lineIndex, taxableBase(item, List.of(unit)))).toList();
    }

    private static List<TaxAdjustment> stagedReductions(PolicySnapshot policy, DeclarationScenario scenario) {
        return policy.adjustments().stream()
            .filter(adjustment -> adjustment.stage() == AdjustmentStage.BEFORE_NEXT_TAXES)
            .filter(adjustment -> adjustment.scenarios().contains(scenario))
            .sorted(Comparator.comparingInt(TaxAdjustment::order))
            .toList();
    }

    /**
     * 공제 배분 순서 (D5)
     * - HIGHEST_RATE_FIRST: 실효 세율이 높은 물품부터 공제한다. 같은 공제 금액으로 세금이 가장 많이 줄어든다.
     *   세율이 같으면 비싼 물품부터, 금액도 같으면 입력 순서. 세율을 모르는 물품(세금 단계 없음)은 실효 세율 0 으로 보아 맨 뒤에 둔다.
     * - DOMESTIC_THEN_HIGHEST_RATE: 입국장에서 산 내국물품을 먼저 공제하고, 나머지는 위와 같다.
     * - INPUT_ORDER: 입력 순서대로 공제한다.
     */
    private static Comparator<AllocationUnit> deductionOrder(DeductionOrder order) {
        Comparator<AllocationUnit> inputOrder = Comparator.comparingInt(AllocationUnit::lineIndex)
            .thenComparingInt(AllocationUnit::unitIndex);
        if (order == DeductionOrder.INPUT_ORDER) {
            return inputOrder;
        }
        return Comparator.comparing(AllocationUnit::deductFirst, Comparator.reverseOrder())
            .thenComparing(AllocationUnit::effectiveRate, Comparator.reverseOrder())
            .thenComparing(AllocationUnit::taxValue, Comparator.reverseOrder()).thenComparing(inputOrder);
    }

    /**
     * 과세 묶음(품목 행 전체 또는 물품 1개)의 과세 대상: 금액 = 행 금액 x (과세 몫 합 / 수량), 개수·용량·중량 = 물품 1개 측정값 x 과세 몫 합
     */
    private static TaxBase taxableBase(TaxableItem item, List<AllocationUnit> units) {
        BigDecimal taxedUnits = units.stream().map(AllocationUnit::taxable).reduce(BigDecimal.ZERO, BigDecimal::add);
        AllocationUnit sample = units.getFirst();
        return new TaxBase(item,
            item.taxValue().multiply(Decimals.div(taxedUnits, BigDecimal.valueOf(item.quantity()))),
            scaled(sample.measure(MeasureBasis.PIECE), taxedUnits),
            scaled(sample.measure(MeasureBasis.VOLUME_ML), taxedUnits),
            scaled(sample.measure(MeasureBasis.MASS_GRAM), taxedUnits));
    }

    private static BigDecimal scaled(BigDecimal perUnit, BigDecimal count) {
        return perUnit == null ? null : perUnit.multiply(count);
    }

    private ItemAssessment assess(TaxableItem item, List<AllocationUnit> units, LineTax tax,
                                  List<List<TaxStep>> components) {
        BigDecimal quantity = BigDecimal.valueOf(item.quantity());
        BigDecimal exempt = units.stream().map(AllocationUnit::exempt).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal taxed = units.stream().map(AllocationUnit::taxable).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<String> rules = units.stream().flatMap(unit -> unit.exemptedByRules().stream()).distinct().toList();
        return new ItemAssessment(item.itemId(), item.recipientId(),
            Decimals.report(item.taxValue().multiply(Decimals.div(exempt, quantity))),
            Decimals.report(item.taxValue().multiply(Decimals.div(taxed, quantity))),
            Decimals.report(item.limitValue().multiply(Decimals.div(taxed, quantity))),
            rules, report(tax.components()), Decimals.report(tax.total()),
            taxed.signum() == 0 ? List.of()
                : stepEngine.applicableSteps(components, taxableBase(item, units)));
    }

    private static Map<String, BigDecimal> report(Map<String, BigDecimal> components) {
        Map<String, BigDecimal> reported = new LinkedHashMap<>();
        components.forEach((key, value) -> reported.put(key, Decimals.report(value)));
        return reported;
    }
}
