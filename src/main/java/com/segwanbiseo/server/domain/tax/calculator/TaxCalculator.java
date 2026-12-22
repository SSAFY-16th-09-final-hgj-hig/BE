package com.segwanbiseo.server.domain.tax.calculator;

import com.segwanbiseo.server.domain.tax.calculator.allocation.AllocationUnit;
import com.segwanbiseo.server.domain.tax.calculator.allowance.AllowanceEngine;
import com.segwanbiseo.server.domain.tax.calculator.allowance.ExceedStrategy;
import com.segwanbiseo.server.domain.tax.calculator.allowance.ExcessOnlyStrategy;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.CalculationRequest;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.CalculationResult;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ItemAssessment;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleEvaluation;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleStatus;
import com.segwanbiseo.server.domain.tax.calculator.support.Decimals;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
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
 * 3. 품목 행별로 면세·과세 금액을 모은다.
 * (세금 단계, 감면·가산, 수취자 분배는 다음 단계에서 붙는다. 그전까지 세액·분배 결과는 비어 있다.)
 */
@Component
public class TaxCalculator {

    private final AllowanceEngine allowanceEngine;
    private final PolicyValidator validator;

    public TaxCalculator(List<ExceedStrategy> exceedStrategies) {
        this.allowanceEngine = new AllowanceEngine(exceedStrategies);
        this.validator = new PolicyValidator(new EngineCapabilities(allowanceEngine.supportedModes(), Set.of(),
            Set.of(), Set.of()));
    }

    /**
     * 기본 전략으로 만든 계산기 (스프링 없이 쓸 때)
     */
    public static TaxCalculator withDefaults() {
        return new TaxCalculator(List.of(new ExcessOnlyStrategy()));
    }

    public CalculationResult calculate(CalculationRequest request) {
        validator.validate(request);
        PolicySnapshot policy = request.policy();
        List<TaxableItem> items = request.items();

        List<List<AllocationUnit>> unitsByLine = expand(items);
        List<AllocationUnit> units = unitsByLine.stream().flatMap(List::stream).toList();
        List<RuleEvaluation> evaluations = allowanceEngine.evaluate(policy, units, inputOrder());

        List<ItemAssessment> assessments = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            assessments.add(assess(items.get(i), unitsByLine.get(i)));
        }
        boolean indeterminate = evaluations.stream().anyMatch(e -> e.status() == RuleStatus.INDETERMINATE);
        List<Long> deductionOrder = items.stream().map(TaxableItem::itemId).toList();
        return new CalculationResult(policy.jurisdictionCode(), policy.limitCurrency(), policy.taxCurrency(),
            evaluations, assessments, deductionOrder, List.of(), List.of(), Set.of(), indeterminate);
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

    private static ItemAssessment assess(TaxableItem item, List<AllocationUnit> units) {
        BigDecimal quantity = BigDecimal.valueOf(item.quantity());
        BigDecimal exempt = units.stream().map(AllocationUnit::exempt).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal taxed = units.stream().map(AllocationUnit::taxable).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<String> rules = units.stream().flatMap(unit -> unit.exemptedByRules().stream()).distinct().toList();
        return new ItemAssessment(item.itemId(), item.recipientId(),
            Decimals.report(item.taxValue().multiply(Decimals.div(exempt, quantity))),
            Decimals.report(item.taxValue().multiply(Decimals.div(taxed, quantity))),
            Decimals.report(item.limitValue().multiply(Decimals.div(taxed, quantity))),
            rules, Map.of(), BigDecimal.ZERO);
    }
}
