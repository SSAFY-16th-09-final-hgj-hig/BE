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
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TransportMode;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TravelerConditions;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AggregationScope;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceLimit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceUnit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Comparison;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ConditionType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Disposition;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ItemSelector;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RuleCondition;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxationMode;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.CalculationResult;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ItemAssessment;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleEvaluation;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleStatus;
import com.segwanbiseo.server.domain.tax.calculator.tax.RateStepStrategy;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * 6단계: 여행자 조건 (나이, 거주, 체류 시간, 이동 수단, 출발 국가, 마지막 면세 이후 경과 일수)
 *
 * 조건이 붙은 규칙 CONDITIONAL(USD 400, 순서 10)을 기본 한도 KR_GENERAL(USD 800, 순서 30) 앞에 둔다.
 * 한도를 넘거나 조건을 만족하지 못한 물품이 어디로 가는지는 onExcess, onIneligible 로 정한다.
 */
class TravelerConditionCalculationTest {

    private static final String CONDITIONAL = "CONDITIONAL";

    private final TaxCalculator calculator = TaxCalculator.withDefaults();

    private CalculationResult calculate(PolicySnapshot policy, TravelerConditions traveler, TaxableItem... items) {
        return calculator.calculate(new CalculationRequest(policy, traveler, List.of(items), SELF));
    }

    private static AllowanceRule conditional(ItemSelector selector, Disposition onIneligible,
                                             RuleCondition... conditions) {
        return new AllowanceRule(CONDITIONAL, 10, selector, List.of(AllowanceLimit.of(AllowanceUnit.AMOUNT, valueOf(400))),
            AggregationScope.SELECTOR, Comparison.LTE, TaxationMode.EXCESS_ONLY, Disposition.NEXT_RULES, onIneligible,
            List.of(conditions));
    }

    private static PolicySnapshot withGeneral(AllowanceRule rule) {
        return Fixtures.policy(Fixtures.krSteps(), rule, Fixtures.krGeneral(Comparison.LTE));
    }

    /**
     * 주류에만 붙는 성인 조건. 미성년자의 주류는 기본 한도로도 넘기지 않고 과세한다.
     */
    private static PolicySnapshot adultLiquor(Disposition onIneligible) {
        return withGeneral(conditional(ItemSelector.of(ItemCategory.LIQUOR), onIneligible,
            RuleCondition.of(ConditionType.MIN_AGE, 19)));
    }

    /**
     * 모든 품목에 붙는 조건 (거주·체류·이동 수단 등 여행자 전체에 대한 조건 확인용)
     */
    private static PolicySnapshot allItems(RuleCondition... conditions) {
        return Fixtures.policy(conditional(ItemSelector.all(), Disposition.TAXABLE, conditions));
    }

    private static TravelerConditions age(Integer years) {
        return new TravelerConditions(years, years, null, null, null, null, null, null, null);
    }

    private static TravelerConditions yearAge(int ageYears, int yearAge) {
        return new TravelerConditions(ageYears, yearAge, null, null, null, null, null, null, null);
    }

    private static TravelerConditions residence(String country) {
        return new TravelerConditions(null, null, country, null, null, null, null, null, null);
    }

    private static TravelerConditions stay(String minHours, String maxHours) {
        return new TravelerConditions(null, null, null, null, null, minHours == null ? null : new BigDecimal(minHours),
            maxHours == null ? null : new BigDecimal(maxHours), null, null);
    }

    private static TravelerConditions transport(TransportMode mode) {
        return new TravelerConditions(null, null, null, null, null, null, null, mode, null);
    }

    private static TravelerConditions departure(String country) {
        return new TravelerConditions(null, null, null, null, country, null, null, null, null);
    }

    private static TravelerConditions daysSinceLastExemption(Integer days) {
        return new TravelerConditions(null, null, null, null, null, null, null, null, days);
    }

    private static RuleEvaluation rule(CalculationResult result, String code) {
        return result.ruleEvaluations().stream().filter(r -> r.ruleCode().equals(code)).findFirst().orElseThrow();
    }

    private static ItemAssessment assessed(CalculationResult result, long itemId) {
        return result.items().stream().filter(i -> i.itemId() == itemId).findFirst().orElseThrow();
    }

    private static TaxableItem liquor() {
        return item(1, ItemCategory.LIQUOR).usd("300").volume(1000).build();
    }

    private static TaxableItem general() {
        return item(2, ItemCategory.GENERAL).usd("500").build();
    }

    /**
     * USD 300 일반 물품 하나로 조건 규칙의 판정만 본다 (한도 USD 400 이내라 조건을 만족하면 WITHIN)
     */
    private RuleStatus status(PolicySnapshot policy, TravelerConditions traveler) {
        return rule(calculate(policy, traveler, item(3, ItemCategory.GENERAL).usd("300").build()), CONDITIONAL)
            .status();
    }

    @Nested
    @DisplayName("나이 조건과 조건 미충족 처리")
    class Age {

        @Test
        @DisplayName("조건을 만족하면 규칙을 적용해 한도 이내 물품을 면세한다")
        void satisfied() {
            CalculationResult result = calculate(adultLiquor(Disposition.TAXABLE), age(20), liquor(), general());

            assertThat(rule(result, CONDITIONAL).status()).isEqualTo(RuleStatus.WITHIN);
            assertThat(assessed(result, 1).exemptedByRules()).containsExactly(CONDITIONAL);
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("0");
            assertThat(result.indeterminate()).isFalse();
        }

        @Test
        @DisplayName("기준 나이와 같으면 만족한다 (이상)")
        void boundary() {
            CalculationResult result = calculate(adultLiquor(Disposition.TAXABLE), age(19), liquor());

            assertThat(rule(result, CONDITIONAL).status()).isEqualTo(RuleStatus.WITHIN);
        }

        @Test
        @DisplayName("onIneligible 이 TAXABLE 이면 조건 미충족 물품을 다음 규칙으로 넘기지 않고 과세한다")
        void ineligibleTaxable() {
            CalculationResult result = calculate(adultLiquor(Disposition.TAXABLE), age(17), liquor(), general());

            RuleEvaluation evaluation = rule(result, CONDITIONAL);
            assertThat(evaluation.status()).isEqualTo(RuleStatus.INELIGIBLE);
            assertThat(evaluation.assumedStatus()).isEqualTo(RuleStatus.INELIGIBLE);
            assertThat(evaluation.buckets()).isEmpty();
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("420000");
            assertThat(assessed(result, 1).exemptedByRules()).isEmpty();
            // 주류가 기본 한도를 쓰지 않으므로 일반 물품은 그대로 면세
            assertThat(rule(result, "KR_GENERAL").buckets().getFirst().limits().getFirst().used())
                .isEqualByComparingTo("500");
            assertThat(assessed(result, 2).taxableValue()).isEqualByComparingTo("0");
            assertThat(result.indeterminate()).isFalse();
        }

        @Test
        @DisplayName("onIneligible 이 NEXT_RULES 면 조건 미충족 물품을 다음 규칙(기본 한도)으로 넘긴다")
        void ineligibleNextRules() {
            CalculationResult result = calculate(adultLiquor(Disposition.NEXT_RULES), age(17), liquor(), general());

            assertThat(rule(result, CONDITIONAL).status()).isEqualTo(RuleStatus.INELIGIBLE);
            assertThat(rule(result, "KR_GENERAL").buckets().getFirst().limits().getFirst().used())
                .isEqualByComparingTo("800");
            assertThat(assessed(result, 1).exemptedByRules()).containsExactly("KR_GENERAL");
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("0");
        }

        @Test
        @DisplayName("나이를 모르면 만족한다고 가정해 계산하고 판정 불가로 표시하며 필요한 입력을 알려준다")
        void unknown() {
            CalculationResult result = calculate(adultLiquor(Disposition.TAXABLE), null, liquor(), general());

            RuleEvaluation evaluation = rule(result, CONDITIONAL);
            assertThat(evaluation.status()).isEqualTo(RuleStatus.INDETERMINATE);
            assertThat(evaluation.assumedStatus()).isEqualTo(RuleStatus.WITHIN);
            assertThat(evaluation.missingInputs()).containsExactly("ageYears");
            assertThat(assessed(result, 1).exemptedByRules()).containsExactly(CONDITIONAL);
            assertThat(result.indeterminate()).isTrue();
        }

        @Test
        @DisplayName("규칙에 해당하는 물품이 없으면 조건을 묻지 않는다")
        void noItems() {
            CalculationResult result = calculate(adultLiquor(Disposition.TAXABLE), null, general());

            RuleEvaluation evaluation = rule(result, CONDITIONAL);
            assertThat(evaluation.status()).isEqualTo(RuleStatus.NO_ITEMS);
            assertThat(evaluation.missingInputs()).isEmpty();
            assertThat(result.indeterminate()).isFalse();
        }

        @Test
        @DisplayName("최대 나이 조건은 기준 나이 이하일 때 만족한다")
        void maxAge() {
            PolicySnapshot policy = allItems(RuleCondition.of(ConditionType.MAX_AGE, 12));

            assertThat(status(policy, age(12))).isEqualTo(RuleStatus.WITHIN);
            assertThat(status(policy, age(13))).isEqualTo(RuleStatus.INELIGIBLE);
        }

        @Test
        void 연_나이_조건은_생일이_지나지_않아도_만족한다() {
            PolicySnapshot policy = allItems(RuleCondition.of(ConditionType.MIN_YEAR_AGE, 19));

            assertThat(status(policy, yearAge(18, 19))).isEqualTo(RuleStatus.WITHIN);
            assertThat(status(policy, yearAge(17, 18))).isEqualTo(RuleStatus.INELIGIBLE);
            assertThat(rule(calculate(policy, null, general()), CONDITIONAL).missingInputs())
                .containsExactly("yearAge");
        }
    }

    @Nested
    @DisplayName("거주 조건")
    class Residency {

        @Test
        @DisplayName("거주 국가가 관할 소속 국가면 거주자다")
        void resident() {
            PolicySnapshot policy = allItems(RuleCondition.of(ConditionType.RESIDENT));

            assertThat(status(policy, residence("KR"))).isEqualTo(RuleStatus.WITHIN);
            assertThat(status(policy, residence("US"))).isEqualTo(RuleStatus.INELIGIBLE);
        }

        @Test
        @DisplayName("비거주자 조건은 반대로 판정한다")
        void nonResident() {
            PolicySnapshot policy = allItems(RuleCondition.of(ConditionType.NON_RESIDENT));

            assertThat(status(policy, residence("US"))).isEqualTo(RuleStatus.WITHIN);
            assertThat(status(policy, residence("KR"))).isEqualTo(RuleStatus.INELIGIBLE);
        }

        @Test
        @DisplayName("거주 국가를 모르면 residenceCountry 를 요청한다")
        void unknown() {
            CalculationResult result = calculate(allItems(RuleCondition.of(ConditionType.RESIDENT)), null, general());

            assertThat(rule(result, CONDITIONAL).missingInputs()).containsExactly("residenceCountry");
        }
    }

    @Nested
    @DisplayName("체류 시간 조건 (날짜만 알면 체류 시간은 구간으로 들어온다)")
    class StayHours {

        @Test
        @DisplayName("최소 체류: 구간 전체가 기준 이상이면 만족, 전체가 미만이면 미충족, 걸치면 판정 불가")
        void minStay() {
            PolicySnapshot policy = allItems(RuleCondition.of(ConditionType.MIN_STAY_HOURS, 48));

            assertThat(status(policy, stay("48", "72"))).isEqualTo(RuleStatus.WITHIN);
            assertThat(status(policy, stay("10", "47"))).isEqualTo(RuleStatus.INELIGIBLE);
            assertThat(status(policy, stay("24", "72"))).isEqualTo(RuleStatus.INDETERMINATE);
            assertThat(status(policy, stay(null, null))).isEqualTo(RuleStatus.INDETERMINATE);
        }

        @Test
        @DisplayName("최대 체류(미만): 구간 전체가 기준 미만이면 만족, 전체가 이상이면 미충족")
        void maxStayExclusive() {
            PolicySnapshot policy = allItems(RuleCondition.of(ConditionType.MAX_STAY_HOURS_EXCLUSIVE, 48));

            assertThat(status(policy, stay("10", "47"))).isEqualTo(RuleStatus.WITHIN);
            assertThat(status(policy, stay("48", "72"))).isEqualTo(RuleStatus.INELIGIBLE);
            assertThat(status(policy, stay("24", "72"))).isEqualTo(RuleStatus.INDETERMINATE);
        }

        @Test
        @DisplayName("판정 불가면 stayHours 를 요청한다")
        void missingInput() {
            CalculationResult result = calculate(allItems(RuleCondition.of(ConditionType.MIN_STAY_HOURS, 48)),
                stay("24", "72"), general());

            assertThat(rule(result, CONDITIONAL).missingInputs()).containsExactly("stayHours");
        }
    }

    @Nested
    @DisplayName("이동 수단·출발 국가·마지막 면세 조건")
    class OtherConditions {

        @Test
        @DisplayName("이동 수단이 목록에 있어야 한다")
        void transportMode() {
            PolicySnapshot policy = allItems(RuleCondition.of(ConditionType.TRANSPORT_MODE_IN, Set.of("AIR", "SEA")));

            assertThat(status(policy, transport(TransportMode.AIR))).isEqualTo(RuleStatus.WITHIN);
            assertThat(status(policy, transport(TransportMode.LAND))).isEqualTo(RuleStatus.INELIGIBLE);
            assertThat(status(policy, transport(null))).isEqualTo(RuleStatus.INDETERMINATE);
        }

        @Test
        @DisplayName("출발 국가가 목록에 있어야 하거나(IN) 없어야 한다(NOT_IN)")
        void departureCountry() {
            PolicySnapshot in = allItems(RuleCondition.of(ConditionType.DEPARTURE_COUNTRY_IN, Set.of("MX", "CA")));
            PolicySnapshot notIn = allItems(RuleCondition.of(ConditionType.DEPARTURE_COUNTRY_NOT_IN, Set.of("MX")));

            assertThat(status(in, departure("MX"))).isEqualTo(RuleStatus.WITHIN);
            assertThat(status(in, departure("PH"))).isEqualTo(RuleStatus.INELIGIBLE);
            assertThat(status(notIn, departure("PH"))).isEqualTo(RuleStatus.WITHIN);
            assertThat(status(notIn, departure("MX"))).isEqualTo(RuleStatus.INELIGIBLE);
        }

        @Test
        @DisplayName("마지막 면세 사용 후 기준 일수 이상 지나야 한다")
        void lastExemption() {
            PolicySnapshot policy = allItems(RuleCondition.of(ConditionType.MIN_DAYS_SINCE_LAST_EXEMPTION, 30));

            assertThat(status(policy, daysSinceLastExemption(30))).isEqualTo(RuleStatus.WITHIN);
            assertThat(status(policy, daysSinceLastExemption(10))).isEqualTo(RuleStatus.INELIGIBLE);
            assertThat(status(policy, daysSinceLastExemption(null))).isEqualTo(RuleStatus.INDETERMINATE);
        }
    }

    @Nested
    @DisplayName("조건 여러 개 (AND)")
    class Multiple {

        private final PolicySnapshot policy = allItems(RuleCondition.of(ConditionType.MIN_AGE, 19),
            RuleCondition.of(ConditionType.RESIDENT));

        @Test
        @DisplayName("하나라도 미충족이 확실하면 다른 조건을 몰라도 INELIGIBLE 이다")
        void anyFalse() {
            CalculationResult result = calculate(policy,
                new TravelerConditions(null, null, "US", null, null, null, null, null, null), general());

            assertThat(rule(result, CONDITIONAL).status()).isEqualTo(RuleStatus.INELIGIBLE);
            assertThat(assessed(result, 2).taxableValue()).isEqualByComparingTo("700000");
        }

        @Test
        @DisplayName("미충족이 없고 모르는 조건이 있으면 부족한 입력을 모두 알려준다")
        void allUnknown() {
            CalculationResult result = calculate(policy, null, general());

            RuleEvaluation evaluation = rule(result, CONDITIONAL);
            assertThat(evaluation.status()).isEqualTo(RuleStatus.INDETERMINATE);
            assertThat(evaluation.missingInputs()).containsExactlyInAnyOrder("ageYears", "residenceCountry");
        }

        @Test
        @DisplayName("모두 만족하면 규칙을 적용한다")
        void allSatisfied() {
            CalculationResult result = calculate(policy,
                new TravelerConditions(30, 30, "KR", null, null, null, null, null, null), general());

            assertThat(rule(result, CONDITIONAL).status()).isEqualTo(RuleStatus.EXCEEDED);
            assertThat(assessed(result, 2).taxableValue()).isEqualByComparingTo("140000");
        }
    }

    @Nested
    @DisplayName("조건 정책 검증")
    class Validation {

        private void assertRejected(PolicySnapshot policy, String message) {
            assertThatThrownBy(() -> calculate(policy, null, general()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(message);
        }

        @Test
        @DisplayName("판정기가 등록되지 않은 조건을 쓰는 정책은 거부한다")
        void unsupported() {
            TaxCalculator withoutConditions = new TaxCalculator(List.of(new ExcessOnlyStrategy()), List.of(),
                List.of(new RateStepStrategy()), List.of());

            assertThatThrownBy(() -> withoutConditions.calculate(new CalculationRequest(
                adultLiquor(Disposition.TAXABLE), null, List.of(liquor()), SELF)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("지원하지 않는 조건 MIN_AGE");
        }

        @Test
        @DisplayName("숫자가 필요한 조건에 숫자가 없거나 음수면 거부한다")
        void missingNumber() {
            assertRejected(allItems(RuleCondition.of(ConditionType.MIN_AGE)), "0 이상의 정수가 필요합니다");
            assertRejected(allItems(new RuleCondition(ConditionType.MIN_STAY_HOURS, valueOf(-1), null)),
                "0 이상의 숫자가 필요합니다");
        }

        @Test
        @DisplayName("나이·일수 조건에 소수를 넣으면 거부한다")
        void fractionalWholeNumber() {
            assertRejected(allItems(new RuleCondition(ConditionType.MIN_AGE, new BigDecimal("19.5"), null)),
                "0 이상의 정수가 필요합니다");
        }

        @Test
        @DisplayName("체류 시간 조건은 소수를 허용한다")
        void fractionalHours() {
            PolicySnapshot policy = allItems(new RuleCondition(ConditionType.MIN_STAY_HOURS, new BigDecimal("47.5"), null));

            assertThat(status(policy, stay("48", "72"))).isEqualTo(RuleStatus.WITHIN);
        }

        @Test
        @DisplayName("목록이 필요한 조건에 목록이 없거나 모르는 이동 수단이 있으면 거부한다")
        void values() {
            assertRejected(allItems(RuleCondition.of(ConditionType.DEPARTURE_COUNTRY_IN)), "값 목록이 필요합니다");
            assertRejected(allItems(RuleCondition.of(ConditionType.TRANSPORT_MODE_IN, Set.of("AIR", "ROCKET"))),
                "알 수 없는 이동 수단");
        }

        @Test
        @DisplayName("거주 조건에는 관할 소속 국가가 필요하다")
        void memberCountries() {
            PolicySnapshot base = allItems(RuleCondition.of(ConditionType.RESIDENT));
            PolicySnapshot noMembers = new PolicySnapshot(base.jurisdictionCode(), Set.of(), base.limitCurrency(),
                base.taxCurrency(), base.rounding(), base.deductionOrder(), base.allowanceRules(), base.taxSteps(),
                base.adjustments());

            assertRejected(noMembers, "관할 소속 국가가 필요합니다");
        }
    }
}
