package com.segwanbiseo.server.domain.tax.calculator;

import static com.segwanbiseo.server.domain.tax.calculator.Fixtures.SELF;
import static com.segwanbiseo.server.domain.tax.calculator.Fixtures.adult;
import static com.segwanbiseo.server.domain.tax.calculator.Fixtures.item;
import static java.math.BigDecimal.valueOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.CalculationRequest;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TravelerConditions;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AggregationScope;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceLimit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceUnit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Comparison;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ConditionType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeclarationScenario;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeductionOrder;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Disposition;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ItemSelector;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.MeasureBasis;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RoundingRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RuleCondition;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxTier;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxationMode;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.CalculationResult;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ItemAssessment;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleEvaluation;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleStatus;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * 8단계: 남은 계산 방식
 * - 과세 방식: 품목군 전액 과세(CATEGORY_FULL), 전체 전액 과세(ALL_FULL)
 * - 세금 계산: 구간 세율(TIERED), 단위당 정액(PER_UNIT)
 * - 한도 단위: 환산 단위(EQUIVALENT)
 *
 * 나라 이름은 정책 모양을 보여주기 위한 것이며, 숫자는 테스트 데이터다 (공식 정책은 #24 시드).
 */
class TaxationModeCalculationTest {

    private final TaxCalculator calculator = TaxCalculator.withDefaults();

    private CalculationResult calculate(PolicySnapshot policy, TravelerConditions traveler, TaxableItem... items) {
        return calculator.calculate(new CalculationRequest(policy, traveler, List.of(items), SELF));
    }

    private static RuleEvaluation rule(CalculationResult result, String code) {
        return result.ruleEvaluations().stream().filter(r -> r.ruleCode().equals(code)).findFirst().orElseThrow();
    }

    private static ItemAssessment assessed(CalculationResult result, long itemId) {
        return result.items().stream().filter(i -> i.itemId() == itemId).findFirst().orElseThrow();
    }

    private static BigDecimal total(CalculationResult result, DeclarationScenario scenario) {
        return result.scenarios().stream().filter(s -> s.scenario() == scenario).findFirst().orElseThrow().total();
    }

    private static BigDecimal selfReported(CalculationResult result) {
        return total(result, DeclarationScenario.SELF_REPORTED);
    }

    @Nested
    @DisplayName("품목군 전액 과세 + 그룹 집계: 일본형 소액 면세 (같은 품목 합계 1만 엔 이하 면세)")
    class SmallItem {

        @Test
        @DisplayName("그룹 합계 1만 엔 이하는 면세하고, 넘는 그룹은 기본 한도로 넘긴다")
        void smallItemExemption() {
            CalculationResult result = calculate(Fixtures.jp(), adult(),
                item(1, ItemCategory.GENERAL).group("CHOCOLATE").quantity(9).amount("9000").build(),
                item(2, ItemCategory.GENERAL).group("TIE").quantity(2).amount("10000").build(),
                item(3, ItemCategory.GENERAL).group("SCARF").amount("10001").build());

            RuleEvaluation small = rule(result, "JP_SMALL_ITEM");
            assertThat(small.buckets()).hasSize(3);
            assertThat(small.status()).isEqualTo(RuleStatus.EXCEEDED);
            assertThat(assessed(result, 1).exemptedByRules()).containsExactly("JP_SMALL_ITEM");
            assertThat(assessed(result, 2).exemptedByRules()).containsExactly("JP_SMALL_ITEM");
            assertThat(assessed(result, 3).exemptedByRules()).containsExactly("JP_GENERAL");
            // 소액 면세 품목은 20만 엔 합계에 들어가지 않는다
            assertThat(rule(result, "JP_GENERAL").buckets().getFirst().limits().getFirst().used())
                .isEqualByComparingTo("10001");
            assertThat(selfReported(result)).isEqualByComparingTo("0");
        }

        @Test
        @DisplayName("같은 그룹 키를 가진 여러 품목 행은 합계로 판정한다")
        void groupSpansLines() {
            CalculationResult result = calculate(Fixtures.jp(), adult(),
                item(1, ItemCategory.GENERAL).group("TIE").amount("6000").build(),
                item(2, ItemCategory.GENERAL).group("TIE").amount("5000").build());

            assertThat(rule(result, "JP_SMALL_ITEM").buckets()).hasSize(1);
            assertThat(assessed(result, 1).exemptedByRules()).containsExactly("JP_GENERAL");
            assertThat(assessed(result, 2).exemptedByRules()).containsExactly("JP_GENERAL");
        }

        @Test
        @DisplayName("그룹 키가 없으면 품목 행 하나를 한 그룹으로 본다")
        void noGroupKey() {
            CalculationResult result = calculate(Fixtures.jp(), adult(),
                item(1, ItemCategory.GENERAL).amount("6000").build(),
                item(2, ItemCategory.GENERAL).amount("5000").build());

            assertThat(rule(result, "JP_SMALL_ITEM").buckets()).hasSize(2);
            assertThat(assessed(result, 1).exemptedByRules()).containsExactly("JP_SMALL_ITEM");
            assertThat(assessed(result, 2).exemptedByRules()).containsExactly("JP_SMALL_ITEM");
        }

        @Test
        @DisplayName("비교 연산자가 미만이면 정확히 1만 엔인 그룹은 소액 면세가 아니다")
        void lessThan() {
            CalculationResult result = calculate(Fixtures.jp(Comparison.LT), adult(),
                item(1, ItemCategory.GENERAL).group("TIE").quantity(2).amount("10000").build());

            assertThat(assessed(result, 1).exemptedByRules()).containsExactly("JP_GENERAL");
        }

        @Test
        @DisplayName("소액 면세에서 빠진 품목도 20만 엔을 넘으면 과세한다")
        void overflowToGeneralAndTaxed() {
            CalculationResult result = calculate(Fixtures.jp(), adult(),
                item(1, ItemCategory.GENERAL).group("BAG").amount("150000").build(),
                item(2, ItemCategory.GENERAL).group("WATCH").amount("100000").build(),
                item(3, ItemCategory.GENERAL).group("CANDY").quantity(5).amount("5000").build());

            assertThat(assessed(result, 3).exemptedByRules()).containsExactly("JP_SMALL_ITEM");
            assertThat(assessed(result, 2).taxableValue()).isEqualByComparingTo("100000");
            assertThat(selfReported(result)).isEqualByComparingTo("15000");
        }
    }

    @Nested
    @DisplayName("품목군 전액 과세: 한도를 넘으면 그 규칙의 물품을 하나도 면세하지 않는다")
    class CategoryFull {

        private PolicySnapshot perfumePolicy() {
            AllowanceRule perfume = new AllowanceRule("PERFUME", 10, ItemSelector.of(ItemCategory.PERFUME),
                List.of(AllowanceLimit.of(AllowanceUnit.MILLILITER, valueOf(100))), AggregationScope.SELECTOR,
                Comparison.LTE, TaxationMode.CATEGORY_FULL, Disposition.TAXABLE, Disposition.TAXABLE, List.of());
            return new PolicySnapshot("XX", Set.of(), "USD", "USD", new RoundingRule(2, RoundingMode.DOWN),
                DeductionOrder.HIGHEST_RATE_FIRST, List.of(perfume),
                List.of(TaxStep.rate("DUTY", 10, ItemSelector.all(), new BigDecimal("0.10"))), List.of());
        }

        @Test
        @DisplayName("100ml 한도에 60ml 2병이면 2병 모두 과세한다")
        void exceeded() {
            CalculationResult result = calculate(perfumePolicy(), adult(),
                item(1, ItemCategory.PERFUME).quantity(2).volume(60).amount("200").build());

            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("200");
            assertThat(assessed(result, 1).exemptedByRules()).isEmpty();
            assertThat(selfReported(result)).isEqualByComparingTo("20");
        }

        @Test
        @DisplayName("한도 이내면 전부 면세한다")
        void within() {
            CalculationResult result = calculate(perfumePolicy(), adult(),
                item(1, ItemCategory.PERFUME).volume(100).amount("150").build());

            assertThat(assessed(result, 1).exemptedByRules()).containsExactly("PERFUME");
            assertThat(selfReported(result)).isEqualByComparingTo("0");
        }
    }

    @Nested
    @DisplayName("전체 전액 과세: 한도를 넘으면 다른 규칙으로 면세된 물품까지 모두 과세하고 계산을 끝낸다")
    class AllFull {

        private PolicySnapshot policy() {
            AllowanceRule liquor = new AllowanceRule("LIQUOR", 10, ItemSelector.of(ItemCategory.LIQUOR),
                List.of(AllowanceLimit.of(AllowanceUnit.LITER, new BigDecimal("2.25"))), AggregationScope.SELECTOR,
                Comparison.LTE, TaxationMode.ITEM_SELECTION, Disposition.TAXABLE, Disposition.TAXABLE, List.of());
            AllowanceRule general = new AllowanceRule("GENERAL", 20, ItemSelector.of(ItemCategory.GENERAL),
                List.of(AllowanceLimit.of(AllowanceUnit.AMOUNT, valueOf(900))), AggregationScope.SELECTOR,
                Comparison.LTE, TaxationMode.ALL_FULL, Disposition.TAXABLE, Disposition.TAXABLE, List.of());
            AllowanceRule perfume = new AllowanceRule("PERFUME", 30, ItemSelector.of(ItemCategory.PERFUME),
                List.of(AllowanceLimit.of(AllowanceUnit.AMOUNT, valueOf(500))), AggregationScope.SELECTOR,
                Comparison.LTE, TaxationMode.EXCESS_ONLY, Disposition.TAXABLE, Disposition.TAXABLE, List.of());
            List<TaxStep> steps = List.of(
                TaxStep.rate("DUTY", 10, ItemSelector.all(), new BigDecimal("0.05")),
                TaxStep.rate("GST", 20, ItemSelector.all(), new BigDecimal("0.10"), TaxStep.BASE, "DUTY"));
            return new PolicySnapshot("XX", Set.of(), "USD", "USD", new RoundingRule(2, RoundingMode.HALF_UP),
                DeductionOrder.HIGHEST_RATE_FIRST, List.of(liquor, general, perfume), steps, List.of());
        }

        @Test
        @DisplayName("일반 품목이 한도를 넘으면 앞 규칙으로 면세된 주류와 뒤 규칙의 향수까지 전부 과세한다")
        void exceeded() {
            CalculationResult result = calculate(policy(), adult(),
                item(1, ItemCategory.LIQUOR).volume(1000).amount("50").build(),
                item(2, ItemCategory.GENERAL).amount("1000").build(),
                item(3, ItemCategory.PERFUME).amount("100").build());

            assertThat(rule(result, "GENERAL").status()).isEqualTo(RuleStatus.EXCEEDED);
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("50");
            assertThat(assessed(result, 1).exemptedByRules()).isEmpty();
            assertThat(assessed(result, 3).taxableValue()).isEqualByComparingTo("100");
            // 뒤 규칙은 적용하지 않는다
            assertThat(result.ruleEvaluations()).extracting(RuleEvaluation::ruleCode)
                .containsExactly("LIQUOR", "GENERAL");
            assertThat(result.warnings()).containsExactly("ALL_FULL_TRIGGERED:GENERAL");
            // 확정된 결과에 대한 안내라 판정 불가가 아니다
            assertThat(result.indeterminate()).isFalse();
            // 관세 1,150 x 5% = 57.5, GST (1,150 + 57.5) x 10% = 120.75
            assertThat(selfReported(result)).isEqualByComparingTo("178.25");
        }

        @Test
        @DisplayName("한도 이내면 다른 규칙도 그대로 적용한다")
        void within() {
            CalculationResult result = calculate(policy(), adult(),
                item(1, ItemCategory.LIQUOR).volume(1000).amount("50").build(),
                item(2, ItemCategory.GENERAL).amount("900").build(),
                item(3, ItemCategory.PERFUME).amount("100").build());

            assertThat(result.ruleEvaluations()).hasSize(3);
            assertThat(result.warnings()).isEmpty();
            assertThat(selfReported(result)).isEqualByComparingTo("0");
        }
    }

    @Nested
    @DisplayName("단위당 정액 세금")
    class PerUnit {

        @Test
        @DisplayName("일본형 주류: 넘는 병의 용량에 리터당 200 엔을 매긴다")
        void perLiter() {
            CalculationResult result = calculate(Fixtures.jp(), adult(),
                item(1, ItemCategory.LIQUOR).sub("WINE").quantity(5).volume(750).amount("10000").build());

            // 3병 면세, 2병(1.5 L) 과세
            assertThat(assessed(result, 1).taxComponents().get("LIQUOR_SIMPLE")).isEqualByComparingTo("300");
            assertThat(selfReported(result)).isEqualByComparingTo("300");
        }

        @Test
        @DisplayName("한국형 궐련: 20개비당 594 원")
        void perPieces() {
            CalculationResult result = calculate(Fixtures.krFull(), adult(),
                item(1, ItemCategory.TOBACCO).sub("CIGARETTE").quantity(11).pieces(20).usd("55").build());

            // 200 개비까지 면세(10갑), 1갑 과세
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("7000");
            assertThat(assessed(result, 1).taxComponents().get("TOBACCO_TAX")).isEqualByComparingTo("594");
            // 자진신고 감면 대상(SIMPLE, CUSTOMS)이 아니고, 미신고는 40% 가산
            assertThat(selfReported(result)).isEqualByComparingTo("594");
            assertThat(total(result, DeclarationScenario.UNDECLARED)).isEqualByComparingTo("831");
        }

        @Test
        @DisplayName("측정값이 없으면 그 세금 항목을 계산하지 않고 MISSING_MEASURE 경고와 판정 불가를 돌려준다")
        void missingMeasure() {
            CalculationResult result = calculate(Fixtures.jp(), adult(),
                item(1, ItemCategory.LIQUOR).sub("WINE").amount("1500").build());

            assertThat(rule(result, "JP_LIQUOR").missingInputs()).containsExactly("volumeMl");
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("1500");
            assertThat(assessed(result, 1).taxComponents()).doesNotContainKey("LIQUOR_SIMPLE");
            assertThat(result.warnings()).containsExactly("MISSING_MEASURE:LIQUOR_SIMPLE:1");
            assertThat(result.indeterminate()).isTrue();
        }
    }

    @Nested
    @DisplayName("환산 단위 한도: 한국형 담배 (궐련 1, 시가 4, 파이프 담배 1g = 0.8)")
    class Equivalent {

        @Test
        @DisplayName("궐련 100개비 + 시가 25개비 = 200 단위로 한도 이내")
        void within() {
            CalculationResult result = calculate(Fixtures.krFull(), adult(),
                item(1, ItemCategory.TOBACCO).sub("CIGARETTE").quantity(5).pieces(20).usd("25").build(),
                item(2, ItemCategory.TOBACCO).sub("CIGAR").quantity(25).usd("50").build());

            RuleEvaluation tobacco = rule(result, "KR_TOBACCO");
            assertThat(tobacco.status()).isEqualTo(RuleStatus.WITHIN);
            assertThat(tobacco.buckets().getFirst().limits().getFirst().used()).isEqualByComparingTo("200");
            assertThat(selfReported(result)).isEqualByComparingTo("0");
        }

        @Test
        @DisplayName("중량 기준 환산: 파이프 담배 250g = 200 단위")
        void byMass() {
            CalculationResult result = calculate(Fixtures.krFull(), adult(),
                item(1, ItemCategory.TOBACCO).sub("PIPE").mass(250).usd("40").build());

            assertThat(rule(result, "KR_TOBACCO").buckets().getFirst().limits().getFirst().used())
                .isEqualByComparingTo("200");
            assertThat(rule(result, "KR_TOBACCO").status()).isEqualTo(RuleStatus.WITHIN);
        }

        @Test
        @DisplayName("넘는 시가는 세율이 없어 세율 미확보 경고와 판정 불가를 돌려준다")
        void exceededWithoutTaxStep() {
            CalculationResult result = calculate(Fixtures.krFull(), adult(),
                item(1, ItemCategory.TOBACCO).sub("CIGARETTE").quantity(5).pieces(20).usd("25").build(),
                item(2, ItemCategory.TOBACCO).sub("CIGAR").quantity(26).usd("52").build());

            assertThat(rule(result, "KR_TOBACCO").status()).isEqualTo(RuleStatus.EXCEEDED);
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("0");
            assertThat(assessed(result, 2).taxableValue()).isEqualByComparingTo("2800");
            assertThat(result.warnings()).containsExactly("NO_TAX_STEP:2");
            assertThat(result.indeterminate()).isTrue();
        }

        @Test
        @DisplayName("환산 기준이 없는 세부 분류는 면세하지 않고 판정 불가로 표시한다")
        void unknownSubcategory() {
            CalculationResult result = calculate(Fixtures.krFull(), adult(),
                item(1, ItemCategory.TOBACCO).usd("10").build());

            assertThat(rule(result, "KR_TOBACCO").missingInputs()).containsExactly("subcategory");
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("14000");
        }
    }

    @Nested
    @DisplayName("구간 세율과 여행자 조건: 미국형")
    class Tiered {

        /**
         * - 거주자이고 48시간 이상 체류: USD 800 초과분 과세. 조건 미충족이면 다음 규칙으로
         * - 그 밖: USD 200, 넘으면 전부 과세 (품목군 전액 과세)
         * - 관세: 과세 대상 중 처음 USD 1,000 까지 3%, 그 위로 10%
         */
        private PolicySnapshot policy() {
            AllowanceRule resident = new AllowanceRule("GENERAL_800", 30, ItemSelector.all(),
                List.of(AllowanceLimit.of(AllowanceUnit.AMOUNT, valueOf(800))), AggregationScope.SELECTOR,
                Comparison.LTE, TaxationMode.EXCESS_ONLY, Disposition.TAXABLE, Disposition.NEXT_RULES,
                List.of(RuleCondition.of(ConditionType.RESIDENT), RuleCondition.of(ConditionType.MIN_STAY_HOURS, 48)));
            AllowanceRule shortStay = new AllowanceRule("GENERAL_200", 31, ItemSelector.all(),
                List.of(AllowanceLimit.of(AllowanceUnit.AMOUNT, valueOf(200))), AggregationScope.SELECTOR,
                Comparison.LTE, TaxationMode.CATEGORY_FULL, Disposition.TAXABLE, Disposition.TAXABLE, List.of());
            TaxStep tiered = TaxStep.tiered("DUTY", 10, ItemSelector.all(), List.of(
                new TaxTier(valueOf(1000), new BigDecimal("0.03")), new TaxTier(null, new BigDecimal("0.10"))));
            return new PolicySnapshot("US", Set.of("US"), "USD", "USD", new RoundingRule(2, RoundingMode.HALF_UP),
                DeductionOrder.HIGHEST_RATE_FIRST, List.of(resident, shortStay), List.of(tiered), List.of());
        }

        private TravelerConditions traveler(String residence, long minHours, long maxHours) {
            return new TravelerConditions(30, 30, residence, "US", "JP", valueOf(minHours), valueOf(maxHours), null, null);
        }

        @Test
        @DisplayName("구간은 품목 행을 넘어 누적 과세 대상 금액으로 적용한다")
        void acrossLines() {
            CalculationResult result = calculate(policy(), traveler("US", 72, 96),
                item(1, ItemCategory.GENERAL).amount("1300").build(),
                item(2, ItemCategory.GENERAL).amount("1000").build());

            // 과세 대상 1,500 (행1 500 + 행2 1,000): 처음 1,000 x 3% + 500 x 10% = 80
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("500");
            assertThat(assessed(result, 2).taxableValue()).isEqualByComparingTo("1000");
            // 공제 순서대로 행1 이 먼저 3% 구간을 쓴다: 행1 15, 행2 15 + 50
            assertThat(assessed(result, 1).itemTax()).isEqualByComparingTo("15");
            assertThat(assessed(result, 2).itemTax()).isEqualByComparingTo("65");
            assertThat(selfReported(result)).isEqualByComparingTo("80");
            assertThat(result.deductionOrder()).containsExactly(1L, 2L);
        }

        @Test
        @DisplayName("첫 구간 안이면 낮은 세율만 적용한다")
        void firstTierOnly() {
            CalculationResult result = calculate(policy(), traveler("US", 72, 96),
                item(1, ItemCategory.GENERAL).amount("1500").build());

            assertThat(selfReported(result)).isEqualByComparingTo("21");
        }

        @Test
        @DisplayName("체류 시간 조건을 만족하지 않으면 USD 200 규칙을 적용하고, 넘으면 전부 과세한다")
        void shortStayFallsBack() {
            CalculationResult result = calculate(policy(), traveler("US", 24, 40),
                item(1, ItemCategory.GENERAL).amount("300").build());

            assertThat(rule(result, "GENERAL_800").status()).isEqualTo(RuleStatus.INELIGIBLE);
            assertThat(rule(result, "GENERAL_200").status()).isEqualTo(RuleStatus.EXCEEDED);
            assertThat(selfReported(result)).isEqualByComparingTo("9");
        }

        @Test
        @DisplayName("비거주자는 거주자 한도를 받지 못한다")
        void nonResident() {
            CalculationResult result = calculate(policy(), traveler("KR", 72, 96),
                item(1, ItemCategory.GENERAL).amount("150").build());

            assertThat(rule(result, "GENERAL_800").status()).isEqualTo(RuleStatus.INELIGIBLE);
            assertThat(rule(result, "GENERAL_200").status()).isEqualTo(RuleStatus.WITHIN);
        }

        @Test
        @DisplayName("구간 상한이 오름차순이 아니면 정책을 거부한다")
        void invalidTiers() {
            TaxStep broken = TaxStep.tiered("DUTY", 10, ItemSelector.all(), List.of(
                new TaxTier(valueOf(1000), new BigDecimal("0.03")), new TaxTier(valueOf(500), new BigDecimal("0.10")),
                new TaxTier(null, new BigDecimal("0.20"))));
            PolicySnapshot base = policy();
            PolicySnapshot policy = new PolicySnapshot(base.jurisdictionCode(), base.memberCountries(),
                base.limitCurrency(), base.taxCurrency(), base.rounding(), base.deductionOrder(),
                base.allowanceRules(), List.of(broken), base.adjustments());

            assertThatThrownBy(() -> calculate(policy, traveler("US", 72, 96)))
                .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("단위당 정액 단계에 기준 수량이 없으면 정책을 거부한다")
        void invalidPerUnit() {
            TaxStep broken = TaxStep.perUnit("DUTY", 10, ItemSelector.all(), valueOf(100), MeasureBasis.PIECE, null);
            PolicySnapshot base = policy();
            PolicySnapshot policy = new PolicySnapshot(base.jurisdictionCode(), base.memberCountries(),
                base.limitCurrency(), base.taxCurrency(), base.rounding(), base.deductionOrder(),
                base.allowanceRules(), List.of(broken), base.adjustments());

            assertThatThrownBy(() -> calculate(policy, traveler("US", 72, 96)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("단위당 정액 설정이 없습니다");
        }
    }
}
