package com.segwanbiseo.server.domain.tax.calculator;

import static com.segwanbiseo.server.domain.tax.calculator.Fixtures.SELF;
import static com.segwanbiseo.server.domain.tax.calculator.Fixtures.item;
import static java.math.BigDecimal.valueOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.tax.calculator.allowance.ExcessOnlyStrategy;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.CalculationRequest;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AggregationScope;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceLimit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceUnit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Comparison;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Disposition;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ItemSelector;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxationMode;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.CalculationResult;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ItemAssessment;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.LimitUsage;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleEvaluation;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleStatus;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * 2단계: 기본 한도와 초과분 과세 (면세·과세 금액까지. 세액은 3단계부터)
 */
class AllowanceCalculationTest {

    private final TaxCalculator calculator = TaxCalculator.withDefaults();

    private CalculationResult calculate(PolicySnapshot policy, TaxableItem... items) {
        return calculator.calculate(new CalculationRequest(policy, null, List.of(items), SELF));
    }

    private static RuleEvaluation rule(CalculationResult result, String code) {
        return result.ruleEvaluations().stream().filter(r -> r.ruleCode().equals(code)).findFirst().orElseThrow();
    }

    private static ItemAssessment assessed(CalculationResult result, long itemId) {
        return result.items().stream().filter(i -> i.itemId() == itemId).findFirst().orElseThrow();
    }

    private static LimitUsage usage(RuleEvaluation evaluation) {
        return evaluation.buckets().getFirst().limits().getFirst();
    }

    @Nested
    @DisplayName("한국형 USD 800 초과분 과세")
    class ExcessOnly {

        @Test
        @DisplayName("한도 이내면 전부 면세하고 사용액·잔여액·사용률을 돌려준다")
        void within() {
            CalculationResult result = calculate(Fixtures.kr(), item(1, ItemCategory.GENERAL).usd("700").build());

            RuleEvaluation general = rule(result, "KR_GENERAL");
            assertThat(general.status()).isEqualTo(RuleStatus.WITHIN);
            assertThat(usage(general).limit()).isEqualByComparingTo("800");
            assertThat(usage(general).used()).isEqualByComparingTo("700");
            assertThat(usage(general).remaining()).isEqualByComparingTo("100");
            assertThat(usage(general).usageRate()).isEqualByComparingTo("0.875");
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("0");
            assertThat(assessed(result, 1).exemptValue()).isEqualByComparingTo("980000");
            assertThat(assessed(result, 1).exemptedByRules()).containsExactly("KR_GENERAL");
            assertThat(result.indeterminate()).isFalse();
        }

        @Test
        @DisplayName("한도를 넘으면 USD 800 만큼 공제하고 넘는 부분만 과세 대상으로 남긴다")
        void exceeded() {
            CalculationResult result = calculate(Fixtures.kr(),
                item(1, ItemCategory.GENERAL).usd("600").build(),
                item(2, ItemCategory.GENERAL).usd("400").build());

            RuleEvaluation general = rule(result, "KR_GENERAL");
            assertThat(general.status()).isEqualTo(RuleStatus.EXCEEDED);
            assertThat(usage(general).used()).isEqualByComparingTo("1000");
            assertThat(usage(general).remaining()).isEqualByComparingTo("0");
            assertThat(usage(general).exceeded()).isTrue();
            // 입력 순서대로 600 전부, 400 중 200 공제
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("0");
            assertThat(assessed(result, 2).exemptValue()).isEqualByComparingTo("280000");
            assertThat(assessed(result, 2).taxableValue()).isEqualByComparingTo("280000");
            assertThat(assessed(result, 2).taxableLimitValue()).isEqualByComparingTo("200");
        }

        @Test
        @DisplayName("수량이 여러 개인 품목도 물품 1개 단위로 나눠 공제한다")
        void quantity() {
            CalculationResult result = calculate(Fixtures.kr(),
                item(1, ItemCategory.GENERAL).quantity(3).usd("900").build());

            assertThat(assessed(result, 1).taxableLimitValue()).isEqualByComparingTo("100");
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("140000");
        }

        @Test
        @DisplayName("한도와 같은 금액은 이하(LTE) 비교에서 한도 이내다")
        void boundaryLte() {
            CalculationResult result = calculate(Fixtures.kr(), item(1, ItemCategory.GENERAL).usd("800").build());

            assertThat(rule(result, "KR_GENERAL").status()).isEqualTo(RuleStatus.WITHIN);
        }

        @Test
        @DisplayName("한도와 같은 금액은 미만(LT) 비교에서 초과다")
        void boundaryLt() {
            CalculationResult result = calculate(Fixtures.policy(Fixtures.krGeneral(Comparison.LT)),
                item(1, ItemCategory.GENERAL).usd("800").build());

            assertThat(rule(result, "KR_GENERAL").status()).isEqualTo(RuleStatus.EXCEEDED);
        }

        @Test
        @DisplayName("0.01 USD 초과도 과세 대상으로 남긴다 (중간에 절사하지 않음)")
        void tinyExcess() {
            CalculationResult result = calculate(Fixtures.kr(), item(1, ItemCategory.GENERAL).usd("800.01").build());

            assertThat(assessed(result, 1).taxableLimitValue()).isEqualByComparingTo("0.01");
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("14");
        }

        @Test
        @DisplayName("품목이 없으면 NO_ITEMS 와 전체 잔여 한도를 돌려준다")
        void noItems() {
            CalculationResult result = calculate(Fixtures.kr());

            RuleEvaluation general = rule(result, "KR_GENERAL");
            assertThat(general.status()).isEqualTo(RuleStatus.NO_ITEMS);
            assertThat(usage(general).remaining()).isEqualByComparingTo("800");
        }
    }

    @Nested
    @DisplayName("여러 규칙의 연결")
    class RuleChain {

        private AllowanceRule clothing(Disposition onExcess) {
            return new AllowanceRule("CLOTHING", 10, ItemSelector.all().withTaxClasses("CLOTHING"),
                List.of(AllowanceLimit.of(AllowanceUnit.AMOUNT, valueOf(100))), AggregationScope.SELECTOR,
                Comparison.LTE, TaxationMode.EXCESS_ONLY, onExcess, Disposition.TAXABLE, List.of());
        }

        @Test
        @DisplayName("초과분을 과세(TAXABLE)하면 다음 규칙의 한도를 쓰지 않는다")
        void excessTaxed() {
            CalculationResult result = calculate(
                Fixtures.policy(clothing(Disposition.TAXABLE), Fixtures.krGeneral(Comparison.LTE)),
                item(1, ItemCategory.GENERAL).taxClass("CLOTHING").usd("300").build(),
                item(2, ItemCategory.GENERAL).usd("500").build());

            assertThat(assessed(result, 1).taxableLimitValue()).isEqualByComparingTo("200");
            assertThat(usage(rule(result, "KR_GENERAL")).used()).isEqualByComparingTo("500");
        }

        @Test
        @DisplayName("초과분을 다음 규칙으로 넘기면(NEXT_RULES) 기본 한도에서 다시 공제받는다")
        void excessCarriesOver() {
            CalculationResult result = calculate(
                Fixtures.policy(clothing(Disposition.NEXT_RULES), Fixtures.krGeneral(Comparison.LTE)),
                item(1, ItemCategory.GENERAL).taxClass("CLOTHING").usd("300").build(),
                item(2, ItemCategory.GENERAL).usd("500").build());

            assertThat(usage(rule(result, "KR_GENERAL")).used()).isEqualByComparingTo("700");
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("0");
            assertThat(assessed(result, 1).exemptedByRules()).containsExactly("CLOTHING", "KR_GENERAL");
        }

        @Test
        @DisplayName("어느 면세 규칙에도 해당하지 않는 품목은 전부 과세 대상이다")
        void unmatchedIsTaxed() {
            AllowanceRule liquorOnly = new AllowanceRule("LIQUOR", 10, ItemSelector.of(ItemCategory.LIQUOR),
                List.of(AllowanceLimit.of(AllowanceUnit.AMOUNT, valueOf(400))), AggregationScope.SELECTOR,
                Comparison.LTE, TaxationMode.EXCESS_ONLY, Disposition.TAXABLE, Disposition.TAXABLE, List.of());

            CalculationResult result = calculate(Fixtures.policy(liquorOnly),
                item(1, ItemCategory.GENERAL).usd("50").build());

            assertThat(rule(result, "LIQUOR").status()).isEqualTo(RuleStatus.NO_ITEMS);
            assertThat(assessed(result, 1).taxableLimitValue()).isEqualByComparingTo("50");
        }
    }

    @Test
    @DisplayName("한도를 재는 데 필요한 값(용량)이 없으면 면세하지 않고 판정 불가로 표시한다")
    void missingMeasure() {
        AllowanceRule perfume = new AllowanceRule("PERFUME", 10, ItemSelector.of(ItemCategory.PERFUME),
            List.of(AllowanceLimit.of(AllowanceUnit.MILLILITER, valueOf(100))), AggregationScope.SELECTOR,
            Comparison.LTE, TaxationMode.EXCESS_ONLY, Disposition.TAXABLE, Disposition.TAXABLE, List.of());

        CalculationResult result = calculate(Fixtures.policy(perfume), item(1, ItemCategory.PERFUME).usd("80").build());

        RuleEvaluation evaluation = rule(result, "PERFUME");
        assertThat(evaluation.status()).isEqualTo(RuleStatus.INDETERMINATE);
        assertThat(evaluation.missingInputs()).containsExactly("volumeMl");
        assertThat(assessed(result, 1).taxableLimitValue()).isEqualByComparingTo("80");
        assertThat(result.indeterminate()).isTrue();
    }

    @Test
    @DisplayName("전략이 등록되지 않은 과세 방식은 계산 전에 거부한다")
    void rejectsUnsupportedMode() {
        AllowanceRule selection = new AllowanceRule("JP_GENERAL", 10, ItemSelector.all(),
            List.of(AllowanceLimit.of(AllowanceUnit.AMOUNT, valueOf(200_000))), AggregationScope.SELECTOR,
            Comparison.LTE, TaxationMode.ITEM_SELECTION, Disposition.TAXABLE, Disposition.TAXABLE, List.of());

        TaxCalculator excessOnly = new TaxCalculator(List.of(new ExcessOnlyStrategy()), List.of(), List.of(), List.of());

        assertThatThrownBy(() -> excessOnly.calculate(
            new CalculationRequest(Fixtures.policy(selection), null, List.of(), SELF)))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("지원하지 않는 과세 방식");
    }
}
