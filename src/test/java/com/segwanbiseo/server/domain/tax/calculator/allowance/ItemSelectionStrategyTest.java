package com.segwanbiseo.server.domain.tax.calculator.allowance;

import static java.math.BigDecimal.valueOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.tax.calculator.TaxCalculator;
import com.segwanbiseo.server.domain.tax.calculator.condition.ConditionEvaluators;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.CalculationRequest;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AggregationScope;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceLimit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceUnit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Comparison;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeductionOrder;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Disposition;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ItemSelector;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RoundingRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxationMode;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.CalculationResult;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ItemAssessment;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleEvaluation;
import com.segwanbiseo.server.domain.tax.calculator.tax.RateStepStrategy;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 물품 선택 전략의 근사 처리와 전략 교체. 탐색 노드 상한은 패키지 전용 생성자로만 바꿀 수 있어 같은 패키지에서 검사한다.
 */
class ItemSelectionStrategyTest {

    private static final long SELF = 1L;

    private static PolicySnapshot policy() {
        AllowanceRule general = new AllowanceRule("GENERAL", 10, ItemSelector.all(),
            List.of(AllowanceLimit.of(AllowanceUnit.AMOUNT, valueOf(200_000))), AggregationScope.SELECTOR,
            Comparison.LTE, TaxationMode.ITEM_SELECTION, Disposition.TAXABLE, Disposition.TAXABLE, List.of());
        return new PolicySnapshot("JP", Set.of("JP"), "JPY", "JPY", new RoundingRule(0, RoundingMode.DOWN),
            DeductionOrder.HIGHEST_RATE_FIRST, List.of(general),
            List.of(TaxStep.rate("SIMPLE", 10, ItemSelector.all(), new BigDecimal("0.15"))), List.of());
    }

    /**
     * 비싼 순서로 담으면 150,000 만 면세되지만, 최적은 100,000 x 2
     */
    private static List<TaxableItem> items() {
        return List.of(general(1, "150000", 1), general(2, "100000", 2));
    }

    private static TaxableItem general(long id, String unitPrice, int quantity) {
        BigDecimal value = new BigDecimal(unitPrice).multiply(valueOf(quantity));
        return new TaxableItem(id, SELF, ItemCategory.GENERAL, null, null, null, quantity, value, value, null, null,
            null, null);
    }

    private static CalculationResult calculate(ExceedStrategy strategy) {
        TaxCalculator calculator = new TaxCalculator(List.of(strategy), ConditionEvaluators.defaultEvaluators(),
            List.of(new RateStepStrategy()), List.of());
        return calculator.calculate(new CalculationRequest(policy(), null, items(), SELF));
    }

    private static BigDecimal exempt(CalculationResult result) {
        return result.items().stream().map(ItemAssessment::exemptValue).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Test
    @DisplayName("탐색이 노드 상한 안에서 끝나면 최적 조합을 고르고 근사 표시를 하지 않는다")
    void exact() {
        CalculationResult result = calculate(new ItemSelectionStrategy());

        assertThat(result.ruleEvaluations().getFirst().approximate()).isFalse();
        assertThat(exempt(result)).isEqualByComparingTo("200000");
    }

    @Test
    @DisplayName("탐색이 노드 상한을 넘으면 세금이 큰 물품부터 담는 근사로 바꾸고 approximate 로 표시한다")
    void fallsBackToGreedy() {
        CalculationResult result = calculate(new ItemSelectionStrategy(1));

        RuleEvaluation general = result.ruleEvaluations().getFirst();
        assertThat(general.approximate()).isTrue();
        // 근사여도 한도는 지킨다
        assertThat(exempt(result)).isEqualByComparingTo("150000");
        assertThat(result.scenarios().getFirst().total()).isEqualByComparingTo("30000");
    }

    @Test
    @DisplayName("과세 방식 전략을 교체하면 계산기가 새 전략을 쓴다")
    void customStrategy() {
        AtomicInteger calls = new AtomicInteger();
        ExceedStrategy exemptNothing = new ExceedStrategy() {
            @Override
            public TaxationMode mode() {
                return TaxationMode.ITEM_SELECTION;
            }

            @Override
            public ExceedOutcome apply(ExceedContext context) {
                calls.incrementAndGet();
                return ExceedOutcome.EXACT;
            }
        };

        CalculationResult result = calculate(exemptNothing);

        assertThat(calls).hasValue(1);
        assertThat(exempt(result)).isEqualByComparingTo("0");
        assertThat(result.scenarios().getFirst().total()).isEqualByComparingTo("52500");
    }
}
