package com.segwanbiseo.server.domain.tax.calculator;

import com.segwanbiseo.server.domain.tax.calculator.allocation.AllocationUnit;
import com.segwanbiseo.server.domain.tax.calculator.allowance.AllowanceEngine;
import com.segwanbiseo.server.domain.tax.calculator.allowance.ExceedStrategy;
import com.segwanbiseo.server.domain.tax.calculator.allowance.ExcessOnlyStrategy;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.CalculationRequest;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.CalculationResult;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ItemAssessment;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleEvaluation;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleStatus;
import com.segwanbiseo.server.domain.tax.calculator.support.Decimals;
import com.segwanbiseo.server.domain.tax.calculator.tax.LineTax;
import com.segwanbiseo.server.domain.tax.calculator.tax.RateStepStrategy;
import com.segwanbiseo.server.domain.tax.calculator.tax.TaxBase;
import com.segwanbiseo.server.domain.tax.calculator.tax.TaxStepEngine;
import com.segwanbiseo.server.domain.tax.calculator.tax.TaxStepStrategy;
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
 * 1. 품목 행을 물품 1개 단위로 나눈다.
 * 2. 한도 규칙을 순서대로 적용해 면세 몫과 과세 몫을 정한다.
 * 3. 품목 행별 과세 몫에 세금 단계를 적용한다.
 * (감면·가산, 절사, 수취자 분배는 다음 단계에서 붙는다. 그전까지 신고 상황별 세액·분배 결과는 비어 있다.)
 */
@Component
public class TaxCalculator {

    private final AllowanceEngine allowanceEngine;
    private final TaxStepEngine stepEngine;
    private final PolicyValidator validator;

    public TaxCalculator(List<ExceedStrategy> exceedStrategies, List<TaxStepStrategy> stepStrategies) {
        this.allowanceEngine = new AllowanceEngine(exceedStrategies);
        this.stepEngine = new TaxStepEngine(stepStrategies);
        this.validator = new PolicyValidator(new EngineCapabilities(allowanceEngine.supportedModes(), Set.of(),
            stepEngine.supportedTypes(), Set.of()));
    }

    /**
     * 기본 전략으로 만든 계산기 (스프링 없이 쓸 때)
     */
    public static TaxCalculator withDefaults() {
        return new TaxCalculator(List.of(new ExcessOnlyStrategy()), List.of(new RateStepStrategy()));
    }

    public CalculationResult calculate(CalculationRequest request) {
        validator.validate(request);
        PolicySnapshot policy = request.policy();
        List<TaxableItem> items = request.items();

        List<List<AllocationUnit>> unitsByLine = expand(items);
        List<AllocationUnit> units = unitsByLine.stream().flatMap(List::stream).toList();
        List<RuleEvaluation> evaluations = allowanceEngine.evaluate(policy, units, inputOrder());

        List<List<TaxStep>> components = TaxStepEngine.componentsInOrder(policy.taxSteps());
        Set<String> warnings = new LinkedHashSet<>();
        List<ItemAssessment> assessments = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            TaxableItem item = items.get(i);
            List<AllocationUnit> lineUnits = unitsByLine.get(i);
            LineTax tax = stepEngine.compute(components, new TaxBase(item, taxableValue(item, lineUnits)));
            if (tax.noStep()) {
                warnings.add("NO_TAX_STEP:" + item.itemId());
            }
            assessments.add(assess(item, lineUnits, tax));
        }
        boolean indeterminate = evaluations.stream().anyMatch(e -> e.status() == RuleStatus.INDETERMINATE)
            || !warnings.isEmpty();
        List<Long> deductionOrder = items.stream().map(TaxableItem::itemId).toList();
        return new CalculationResult(policy.jurisdictionCode(), policy.limitCurrency(), policy.taxCurrency(),
            evaluations, assessments, deductionOrder, List.of(), List.of(), Set.copyOf(warnings), indeterminate);
    }

    private static List<List<AllocationUnit>> expand(List<TaxableItem> items) {
        List<List<AllocationUnit>> lines = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            TaxableItem item = items.get(i);
            List<AllocationUnit> units = new ArrayList<>();
            for (int k = 0; k < item.quantity(); k++) {
                units.add(new AllocationUnit(i, k, item));
            }
            lines.add(units);
        }
        return lines;
    }

    /**
     * 공제 배분 순서. 세율이 높은 품목부터 배분하는 순서(D5)는 세금 단계가 생긴 뒤에 붙인다.
     */
    private static Comparator<AllocationUnit> inputOrder() {
        return Comparator.comparingInt(AllocationUnit::lineIndex).thenComparingInt(AllocationUnit::unitIndex);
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
