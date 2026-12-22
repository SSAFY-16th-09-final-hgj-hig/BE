package com.segwanbiseo.server.domain.tax.calculator;

import static com.segwanbiseo.server.domain.tax.calculator.Fixtures.SELF;
import static com.segwanbiseo.server.domain.tax.calculator.Fixtures.item;
import static java.math.BigDecimal.valueOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.CalculationRequest;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AdjustmentType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Comparison;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeclarationScenario;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeductionOrder;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RoundingRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxAdjustment;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.AppliedAdjustment;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.CalculationResult;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ItemAssessment;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ScenarioTax;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * 4단계: 공제 배분 순서(D5), 신고 상황별 감면·가산, 마지막 한 번 절사
 */
class ScenarioTaxCalculationTest {

    private final TaxCalculator calculator = TaxCalculator.withDefaults();

    private CalculationResult calculate(PolicySnapshot policy, TaxableItem... items) {
        return calculator.calculate(new CalculationRequest(policy, null, List.of(items), SELF));
    }

    private static ItemAssessment assessed(CalculationResult result, long itemId) {
        return result.items().stream().filter(i -> i.itemId() == itemId).findFirst().orElseThrow();
    }

    private static ScenarioTax scenario(CalculationResult result, DeclarationScenario scenario) {
        return result.scenarios().stream().filter(s -> s.scenario() == scenario).findFirst().orElseThrow();
    }

    private static void assertTotals(CalculationResult result, long selfReported, long undeclared) {
        assertThat(scenario(result, DeclarationScenario.SELF_REPORTED).total()).isEqualByComparingTo(valueOf(selfReported));
        assertThat(scenario(result, DeclarationScenario.UNDECLARED).total()).isEqualByComparingTo(valueOf(undeclared));
    }

    @Nested
    @DisplayName("공제 배분 순서 (D5)")
    class DeductionOrdering {

        @Test
        @DisplayName("세율이 높은 품목부터 공제해 세금이 가장 적게 나오게 한다")
        void highestRateFirst() {
            CalculationResult result = calculate(Fixtures.kr(),
                item(1, ItemCategory.GENERAL).usd("600").build(),
                item(2, ItemCategory.GENERAL).taxClass("CLOTHING").usd("400").build());

            // 의류(18%) 400 을 먼저 공제하고 남은 400 을 일반(15%) 600 에서 공제 -> 일반 200 USD 과세
            assertThat(result.deductionOrder()).containsExactly(2L, 1L);
            assertThat(assessed(result, 2).taxableValue()).isEqualByComparingTo("0");
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("280000");
            // 280,000 x 15% = 42,000 / 자진신고 30% 감면 29,400 / 미신고 40% 가산 58,800
            assertTotals(result, 29_400, 58_800);
        }

        @Test
        @DisplayName("입력 순서 배분 정책이면 먼저 입력한 품목부터 공제한다")
        void inputOrder() {
            CalculationResult result = calculate(Fixtures.kr(DeductionOrder.INPUT_ORDER, 0),
                item(1, ItemCategory.GENERAL).usd("600").build(),
                item(2, ItemCategory.GENERAL).taxClass("CLOTHING").usd("400").build());

            assertThat(result.deductionOrder()).containsExactly(1L, 2L);
            // 의류 200 USD = 280,000 x 18% = 50,400
            assertThat(assessed(result, 2).itemTax()).isEqualByComparingTo("50400");
            assertTotals(result, 35_280, 70_560);
        }

        @Test
        @DisplayName("주류처럼 누적 세율이 높은 품목은 일반 품목보다 먼저 공제한다")
        void liquorFirst() {
            CalculationResult result = calculate(Fixtures.kr(),
                item(1, ItemCategory.GENERAL).usd("500").build(),
                item(2, ItemCategory.LIQUOR).sub("SPIRITS").volume(1000).usd("500").build());

            assertThat(result.deductionOrder()).containsExactly(2L, 1L);
            assertThat(assessed(result, 2).taxableValue()).isEqualByComparingTo("0");
            assertThat(assessed(result, 1).taxableLimitValue()).isEqualByComparingTo("200");
        }
    }

    @Nested
    @DisplayName("신고 상황별 감면·가산")
    class Adjustments {

        @Test
        @DisplayName("자진신고 감면은 참조 항목(간이세율·관세)만 기준으로 한다")
        void reductionUsesReferencedComponents() {
            CalculationResult result = calculate(Fixtures.kr(),
                item(1, ItemCategory.LIQUOR).sub("SPIRITS").volume(1000).usd("950").build());

            ScenarioTax selfReported = scenario(result, DeclarationScenario.SELF_REPORTED);
            assertThat(selfReported.taxBeforeAdjustment()).isEqualByComparingTo("371380.8");
            AppliedAdjustment reduction = selfReported.adjustments().getFirst();
            assertThat(reduction.code()).isEqualTo("SELF_REPORT_REDUCTION");
            // 관세 63,000 x 30% = 18,900 만 감면 (주세·교육세·부가세는 감면 기준이 아님)
            assertThat(reduction.base()).isEqualByComparingTo("63000");
            assertThat(reduction.amount()).isEqualByComparingTo("-18900");
            assertThat(selfReported.unroundedTotal()).isEqualByComparingTo("352480.8");
            // 미신고: 371,380.8 x 1.4 = 519,933.12
            assertTotals(result, 352_480, 519_933);
        }

        @Test
        @DisplayName("신고 상황에 해당하지 않는 조정은 적용하지 않는다")
        void scenarioFilter() {
            CalculationResult result = calculate(Fixtures.kr(), item(1, ItemCategory.GENERAL).usd("1000").build());

            assertThat(scenario(result, DeclarationScenario.SELF_REPORTED).adjustments())
                .extracting(AppliedAdjustment::code).containsExactly("SELF_REPORT_REDUCTION");
            assertThat(scenario(result, DeclarationScenario.UNDECLARED).adjustments())
                .extracting(AppliedAdjustment::code).containsExactly("UNDECLARED_PENALTY");
        }

        @Test
        @DisplayName("감면은 상한까지만 적용한다")
        void reductionCap() {
            CalculationResult result = calculate(Fixtures.kr(), item(1, ItemCategory.GENERAL).usd("10800").build());

            // 10,000 USD = 14,000,000 x 15% = 2,100,000 / 감면 630,000 -> 상한 200,000
            assertThat(scenario(result, DeclarationScenario.SELF_REPORTED).adjustments().getFirst().amount())
                .isEqualByComparingTo("-200000");
            assertTotals(result, 1_900_000, 2_940_000);
        }

        @Test
        @DisplayName("최저한: 세액이 기준 미만이면 징수하지 않는다")
        void waiveBelow() {
            TaxAdjustment minimum = new TaxAdjustment("MINIMUM", 30,
                Set.of(DeclarationScenario.SELF_REPORTED, DeclarationScenario.UNDECLARED), AdjustmentType.WAIVE_BELOW,
                List.of(TaxAdjustment.TOTAL), null, null, valueOf(10_000));
            PolicySnapshot policy = new PolicySnapshot("KR", Set.of("KR"), "USD", "KRW",
                new RoundingRule(0, RoundingMode.DOWN), DeductionOrder.HIGHEST_RATE_FIRST,
                List.of(Fixtures.krGeneral(Comparison.LTE)), Fixtures.krSteps(), List.of(minimum));

            // 20 USD = 28,000 x 15% = 4,200 < 10,000 -> 0
            assertThat(scenario(calculate(policy, item(1, ItemCategory.GENERAL).usd("820").build()),
                DeclarationScenario.SELF_REPORTED).total()).isEqualByComparingTo("0");
            // 50 USD = 70,000 x 15% = 10,500 -> 그대로
            assertThat(scenario(calculate(policy, item(1, ItemCategory.GENERAL).usd("850").build()),
                DeclarationScenario.SELF_REPORTED).total()).isEqualByComparingTo("10500");
        }

        @Test
        @DisplayName("조정 후 세액은 0 아래로 내려가지 않는다")
        void neverNegative() {
            TaxAdjustment overReduction = new TaxAdjustment("OVER", 10, Set.of(DeclarationScenario.SELF_REPORTED),
                AdjustmentType.REDUCTION, List.of(TaxAdjustment.TOTAL), new BigDecimal("1.5"), null, null);
            PolicySnapshot policy = new PolicySnapshot("KR", Set.of("KR"), "USD", "KRW",
                new RoundingRule(0, RoundingMode.DOWN), DeductionOrder.HIGHEST_RATE_FIRST,
                List.of(Fixtures.krGeneral(Comparison.LTE)), Fixtures.krSteps(), List.of(overReduction));

            CalculationResult result = calculate(policy, item(1, ItemCategory.GENERAL).usd("1000").build());

            assertThat(scenario(result, DeclarationScenario.SELF_REPORTED).total()).isEqualByComparingTo("0");
        }
    }

    @Nested
    @DisplayName("절사는 마지막에 한 번")
    class Rounding {

        @Test
        @DisplayName("1원 단위 절사: 2.1 원 -> 자진신고 1.47 -> 1 / 미신고 2.94 -> 2")
        void oneWon() {
            CalculationResult result = calculate(Fixtures.kr(), item(1, ItemCategory.GENERAL).usd("800.01").build());

            assertThat(scenario(result, DeclarationScenario.SELF_REPORTED).unroundedTotal()).isEqualByComparingTo("1.47");
            assertTotals(result, 1, 2);
        }

        @Test
        @DisplayName("10원 단위 절사: 258.3 원 -> 자진신고 180.81 -> 180 / 미신고 361.62 -> 360")
        void tenWon() {
            CalculationResult result = calculate(Fixtures.kr(DeductionOrder.HIGHEST_RATE_FIRST, -1),
                item(1, ItemCategory.GENERAL).usd("801.23").build());

            assertTotals(result, 180, 360);
        }

        @Test
        @DisplayName("나눗셈 끝자리 오차 때문에 1원이 덜 나오지 않는다")
        void removesDivisionNoise() {
            // 3개 1,000 USD -> 1개 333.33... USD, 공제 800 은 2.4개 -> 과세 0.6개 = 200 USD
            CalculationResult result = calculate(Fixtures.kr(),
                item(1, ItemCategory.GENERAL).quantity(3).usd("1000").build());

            assertThat(scenario(result, DeclarationScenario.SELF_REPORTED).taxBeforeAdjustment())
                .isEqualByComparingTo("42000");
            assertTotals(result, 29_400, 58_800);
        }
    }

    @Test
    @DisplayName("품목이 없으면 모든 신고 상황의 세액이 0")
    void noItems() {
        CalculationResult result = calculate(Fixtures.kr());

        assertThat(result.scenarios()).hasSize(DeclarationScenario.values().length);
        assertTotals(result, 0, 0);
    }
}
