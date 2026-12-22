package com.segwanbiseo.server.domain.tax.calculator;

import static com.segwanbiseo.server.domain.tax.calculator.Fixtures.SELF;
import static com.segwanbiseo.server.domain.tax.calculator.Fixtures.item;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.tax.calculator.allowance.ExcessOnlyStrategy;
import com.segwanbiseo.server.domain.tax.calculator.tax.RateStepStrategy;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.CalculationRequest;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Comparison;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ItemSelector;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxTier;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.CalculationResult;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ItemAssessment;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * 3단계: 과세 몫에 세금 단계(비율 과세, 누적 과세)를 적용한 품목별 세금 (감면·가산·절사 전)
 */
class TaxStepCalculationTest {

    private final TaxCalculator calculator = TaxCalculator.withDefaults();

    private CalculationResult calculate(PolicySnapshot policy, TaxableItem... items) {
        return calculator.calculate(new CalculationRequest(policy, null, List.of(items), SELF));
    }

    private static ItemAssessment assessed(CalculationResult result, long itemId) {
        return result.items().stream().filter(i -> i.itemId() == itemId).findFirst().orElseThrow();
    }

    @Nested
    @DisplayName("간이세율 (비율 과세)")
    class SimpleRate {

        @Test
        @DisplayName("공제 후 과세 대상 금액에만 세율을 적용한다")
        void appliesToTaxableOnly() {
            CalculationResult result = calculate(Fixtures.kr(),
                item(1, ItemCategory.GENERAL).usd("600").build(),
                item(2, ItemCategory.GENERAL).usd("400").build());

            // 200 USD = 280,000 원 x 15%
            assertThat(assessed(result, 2).taxComponents()).containsOnlyKeys("SIMPLE");
            assertThat(assessed(result, 2).taxComponents().get("SIMPLE")).isEqualByComparingTo("42000");
            assertThat(assessed(result, 2).itemTax()).isEqualByComparingTo("42000");
        }

        @Test
        @DisplayName("전부 면세된 품목은 세금 항목이 없다")
        void exemptItemHasNoTax() {
            CalculationResult result = calculate(Fixtures.kr(),
                item(1, ItemCategory.GENERAL).usd("600").build(),
                item(2, ItemCategory.GENERAL).usd("400").build());

            assertThat(assessed(result, 1).taxComponents()).isEmpty();
            assertThat(assessed(result, 1).itemTax()).isEqualByComparingTo("0");
            assertThat(result.warnings()).isEmpty();
        }

        @Test
        @DisplayName("같은 세금 항목에 단계가 여러 개면 더 구체적인 단계 하나만 적용한다 (의류 18%)")
        void mostSpecificStepWins() {
            CalculationResult result = calculate(Fixtures.kr(),
                item(1, ItemCategory.GENERAL).taxClass("CLOTHING").usd("1000").build());

            // 200 USD = 280,000 원 x 18% (15% 단계는 적용하지 않음)
            assertThat(assessed(result, 1).taxComponents()).containsOnlyKeys("SIMPLE");
            assertThat(assessed(result, 1).itemTax()).isEqualByComparingTo("50400");
        }

        @Test
        @DisplayName("소수 금액도 절사하지 않고 그대로 둔다 (절사는 4단계에서 마지막에 한 번)")
        void keepsFraction() {
            CalculationResult result = calculate(Fixtures.kr(), item(1, ItemCategory.GENERAL).usd("800.01").build());

            // 0.01 USD = 14 원 x 15% = 2.1
            assertThat(assessed(result, 1).itemTax()).isEqualByComparingTo("2.1");
        }
    }

    @Nested
    @DisplayName("주류 누적 과세")
    class Cumulative {

        @Test
        @DisplayName("관세 -> 주세 -> 교육세 -> 부가세 순서로 앞 단계 결과를 기준 금액에 더한다")
        void spirits() {
            CalculationResult result = calculate(Fixtures.kr(),
                item(1, ItemCategory.LIQUOR).sub("SPIRITS").volume(1000).usd("950").build());

            ItemAssessment whisky = assessed(result, 1);
            assertThat(whisky.taxableValue()).isEqualByComparingTo("210000");
            assertThat(whisky.taxComponents()).containsOnlyKeys("CUSTOMS", "LIQUOR_TAX", "EDUCATION_TAX", "VAT");
            // 관세 210,000 x 30%
            assertThat(whisky.taxComponents().get("CUSTOMS")).isEqualByComparingTo("63000");
            // 주세 (210,000 + 63,000) x 72%
            assertThat(whisky.taxComponents().get("LIQUOR_TAX")).isEqualByComparingTo("196560");
            // 교육세 196,560 x 30%
            assertThat(whisky.taxComponents().get("EDUCATION_TAX")).isEqualByComparingTo("58968");
            // 부가세 (210,000 + 63,000 + 196,560 + 58,968) x 10%
            assertThat(whisky.taxComponents().get("VAT")).isEqualByComparingTo("52852.8");
            assertThat(whisky.itemTax()).isEqualByComparingTo("371380.8");
        }

        @Test
        @DisplayName("와인은 주세 단계만 와인 세율(30%)로 바뀌고 이후 단계는 바뀐 주세를 기준으로 계산한다")
        void wine() {
            CalculationResult result = calculate(Fixtures.kr(),
                item(1, ItemCategory.LIQUOR).sub("WINE").volume(750).usd("950").build());

            ItemAssessment wine = assessed(result, 1);
            assertThat(wine.taxComponents().get("CUSTOMS")).isEqualByComparingTo("63000");
            // 주세 (210,000 + 63,000) x 30%
            assertThat(wine.taxComponents().get("LIQUOR_TAX")).isEqualByComparingTo("81900");
            assertThat(wine.taxComponents().get("EDUCATION_TAX")).isEqualByComparingTo("24570");
            // 부가세 (210,000 + 63,000 + 81,900 + 24,570) x 10%
            assertThat(wine.taxComponents().get("VAT")).isEqualByComparingTo("37947");
            assertThat(wine.itemTax()).isEqualByComparingTo("207417");
        }

        @Test
        @DisplayName("주류 단계는 일반 품목에 적용하지 않는다")
        void selectorLimitsSteps() {
            CalculationResult result = calculate(Fixtures.kr(),
                item(1, ItemCategory.LIQUOR).sub("SPIRITS").volume(1000).usd("800").build(),
                item(2, ItemCategory.GENERAL).usd("100").build());

            assertThat(assessed(result, 1).itemTax()).isEqualByComparingTo("0");
            assertThat(assessed(result, 2).taxComponents()).containsOnlyKeys("SIMPLE");
        }
    }

    @Test
    @DisplayName("과세 대상인데 적용할 세금 단계가 없으면 경고하고 결과를 확정하지 않는다")
    void noTaxStep() {
        CalculationResult result = calculate(Fixtures.kr(),
            item(1, ItemCategory.GENERAL).usd("800").build(),
            item(2, ItemCategory.TOBACCO).sub("CIGAR").usd("20").build());

        assertThat(assessed(result, 2).taxableValue()).isEqualByComparingTo("28000");
        assertThat(assessed(result, 2).itemTax()).isEqualByComparingTo("0");
        assertThat(result.warnings()).containsExactly("NO_TAX_STEP:2");
        assertThat(result.indeterminate()).isTrue();
    }

    @Test
    @DisplayName("전략이 등록되지 않은 세금 계산 방식(구간 세율)은 계산 전에 거부한다")
    void rejectsUnsupportedStepType() {
        PolicySnapshot policy = Fixtures.policy(List.of(TaxStep.tiered("DUTY", 10, ItemSelector.all(), List.of(
            new TaxTier(null, new BigDecimal("0.03"))))), Fixtures.krGeneral(Comparison.LTE));

        TaxCalculator rateOnly = new TaxCalculator(List.of(new ExcessOnlyStrategy()), List.of(),
            List.of(new RateStepStrategy()), List.of());

        assertThatThrownBy(() -> rateOnly.calculate(new CalculationRequest(policy, null, List.of(), SELF)))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("지원하지 않는 계산 방식");
    }
}
