package com.segwanbiseo.server.domain.tax.calculator;

import com.segwanbiseo.server.domain.tax.calculator.allocation.AllocationUnit;
import com.segwanbiseo.server.domain.tax.calculator.allowance.AllowanceEngine;
import com.segwanbiseo.server.domain.tax.calculator.allowance.ExceedStrategy;
import com.segwanbiseo.server.domain.tax.calculator.allowance.ExcessOnlyStrategy;
import com.segwanbiseo.server.domain.tax.calculator.allowance.ItemSelectionStrategy;
import com.segwanbiseo.server.domain.tax.calculator.condition.ConditionEvaluator;
import com.segwanbiseo.server.domain.tax.calculator.condition.ConditionEvaluators;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.CalculationRequest;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeclarationScenario;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeductionOrder;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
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
import com.segwanbiseo.server.domain.tax.calculator.tax.RateStepStrategy;
import com.segwanbiseo.server.domain.tax.calculator.tax.ReductionAdjustmentStrategy;
import com.segwanbiseo.server.domain.tax.calculator.tax.SurchargeAdjustmentStrategy;
import com.segwanbiseo.server.domain.tax.calculator.tax.TaxBase;
import com.segwanbiseo.server.domain.tax.calculator.tax.TaxStepEngine;
import com.segwanbiseo.server.domain.tax.calculator.tax.TaxStepStrategy;
import com.segwanbiseo.server.domain.tax.calculator.tax.WaiveBelowAdjustmentStrategy;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
 * 3. 품목 행별 과세 몫에 세금 단계를 적용한다.
 * 4. 신고 상황별로 감면·가산을 적용하고 절사 규칙을 마지막에 한 번 적용한다.
 * 5. 신고 상황별 최종 세액을 수취자별로 분배한다.
 */
@Component
public class TaxCalculator {

    private final AllowanceEngine allowanceEngine;
    private final TaxStepEngine stepEngine;
    private final AdjustmentEngine adjustmentEngine;
    private final TaxSplitter splitter = new TaxSplitter();
    private final PolicyValidator validator;

    public TaxCalculator(List<ExceedStrategy> exceedStrategies, List<ConditionEvaluator> conditionEvaluators,
                         List<TaxStepStrategy> stepStrategies, List<AdjustmentStrategy> adjustmentStrategies) {
        ConditionEvaluators conditions = new ConditionEvaluators(conditionEvaluators);
        this.allowanceEngine = new AllowanceEngine(exceedStrategies, conditions);
        this.stepEngine = new TaxStepEngine(stepStrategies);
        this.adjustmentEngine = new AdjustmentEngine(adjustmentStrategies);
        this.validator = new PolicyValidator(new EngineCapabilities(allowanceEngine.supportedModes(),
            conditions.supportedTypes(), stepEngine.supportedTypes(), adjustmentEngine.supportedTypes()));
    }

    /**
     * 기본 전략으로 만든 계산기 (스프링 없이 쓸 때)
     */
    public static TaxCalculator withDefaults() {
        return new TaxCalculator(
            List.of(new ExcessOnlyStrategy(), new ItemSelectionStrategy()),
            ConditionEvaluators.defaultEvaluators(),
            List.of(new RateStepStrategy()),
            List.of(new ReductionAdjustmentStrategy(), new SurchargeAdjustmentStrategy(),
                new WaiveBelowAdjustmentStrategy()));
    }

    public CalculationResult calculate(CalculationRequest request) {
        validator.validate(request);
        PolicySnapshot policy = request.policy();
        List<TaxableItem> items = request.items();

        List<List<TaxStep>> components = TaxStepEngine.componentsInOrder(policy.taxSteps());

        List<List<AllocationUnit>> unitsByLine = expand(items, components);
        List<AllocationUnit> units = unitsByLine.stream().flatMap(List::stream).toList();
        Comparator<AllocationUnit> order = deductionOrder(policy.deductionOrder());
        List<RuleEvaluation> evaluations = allowanceEngine.evaluate(policy, request.traveler(), units, order);

        Set<String> warnings = new LinkedHashSet<>();
        Map<String, BigDecimal> componentTotals = new LinkedHashMap<>();
        List<ItemAssessment> assessments = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            TaxableItem item = items.get(i);
            List<AllocationUnit> lineUnits = unitsByLine.get(i);
            LineTax tax = stepEngine.compute(components, new TaxBase(item, taxableValue(item, lineUnits)));
            if (tax.noStep()) {
                warnings.add("NO_TAX_STEP:" + item.itemId());
            }
            tax.components().forEach((key, value) -> componentTotals.merge(key, value, BigDecimal::add));
            assessments.add(assess(item, lineUnits, tax));
        }

        List<ScenarioTax> scenarios = new ArrayList<>();
        List<ScenarioSplit> splits = new ArrayList<>();
        for (DeclarationScenario scenario : DeclarationScenario.values()) {
            ScenarioTax scenarioTax = adjustmentEngine.apply(policy, componentTotals, scenario);
            scenarios.add(scenarioTax);
            if (request.selfRecipientId() != null) {
                splits.add(splitter.split(scenario, scenarioTax.total(), assessments, request.selfRecipientId(),
                    policy.rounding()));
            }
        }

        boolean indeterminate = evaluations.stream().anyMatch(e -> e.status() == RuleStatus.INDETERMINATE)
            || !warnings.isEmpty();
        List<Long> deductionOrder = unitsByLine.stream()
            .sorted(Comparator.comparing(List::getFirst, order))
            .map(line -> line.getFirst().item().itemId())
            .toList();
        return new CalculationResult(policy.jurisdictionCode(), policy.limitCurrency(), policy.taxCurrency(),
            evaluations, assessments, deductionOrder, scenarios, splits, Set.copyOf(warnings), indeterminate);
    }

    /**
     * 품목 행을 물품 1개 단위로 나누고, 물품 1개가 전부 과세될 때의 세금을 붙인다.
     */
    private List<List<AllocationUnit>> expand(List<TaxableItem> items, List<List<TaxStep>> components) {
        List<List<AllocationUnit>> lines = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            TaxableItem item = items.get(i);
            List<AllocationUnit> units = new ArrayList<>();
            for (int k = 0; k < item.quantity(); k++) {
                units.add(new AllocationUnit(i, k, item));
            }
            BigDecimal standalone = stepEngine.compute(components, new TaxBase(item, units.getFirst().taxValue()))
                .total();
            units.forEach(unit -> unit.assignStandaloneTax(standalone));
            lines.add(units);
        }
        return lines;
    }

    /**
     * 공제 배분 순서 (D5)
     * - HIGHEST_RATE_FIRST: 실효 세율이 높은 물품부터 공제한다. 같은 공제 금액으로 세금이 가장 많이 줄어든다.
     *   세율이 같으면 입력 순서. 세율을 모르는 물품(세금 단계 없음)은 실효 세율 0 으로 보아 맨 뒤에 둔다.
     * - INPUT_ORDER: 입력 순서대로 공제한다.
     */
    private static Comparator<AllocationUnit> deductionOrder(DeductionOrder order) {
        Comparator<AllocationUnit> inputOrder = Comparator.comparingInt(AllocationUnit::lineIndex)
            .thenComparingInt(AllocationUnit::unitIndex);
        if (order == DeductionOrder.INPUT_ORDER) {
            return inputOrder;
        }
        return Comparator.comparing(AllocationUnit::effectiveRate, Comparator.reverseOrder()).thenComparing(inputOrder);
    }

    /**
     * 품목 행의 과세 대상 금액 = 행 금액 x (과세 몫 합 / 수량)
     */
    private static BigDecimal taxableValue(TaxableItem item, List<AllocationUnit> units) {
        BigDecimal taxed = units.stream().map(AllocationUnit::taxable).reduce(BigDecimal.ZERO, BigDecimal::add);
        return item.taxValue().multiply(Decimals.div(taxed, BigDecimal.valueOf(item.quantity())));
    }

    private static ItemAssessment assess(TaxableItem item, List<AllocationUnit> units, LineTax tax) {
        BigDecimal quantity = BigDecimal.valueOf(item.quantity());
        BigDecimal exempt = units.stream().map(AllocationUnit::exempt).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal taxed = units.stream().map(AllocationUnit::taxable).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<String> rules = units.stream().flatMap(unit -> unit.exemptedByRules().stream()).distinct().toList();
        return new ItemAssessment(item.itemId(), item.recipientId(),
            Decimals.report(item.taxValue().multiply(Decimals.div(exempt, quantity))),
            Decimals.report(item.taxValue().multiply(Decimals.div(taxed, quantity))),
            Decimals.report(item.limitValue().multiply(Decimals.div(taxed, quantity))),
            rules, report(tax.components()), Decimals.report(tax.total()));
    }

    private static Map<String, BigDecimal> report(Map<String, BigDecimal> components) {
        Map<String, BigDecimal> reported = new LinkedHashMap<>();
        components.forEach((key, value) -> reported.put(key, Decimals.report(value)));
        return reported;
    }
}
