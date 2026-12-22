package com.segwanbiseo.server.domain.tax.calculator;

import static com.segwanbiseo.server.domain.tax.calculator.Fixtures.SELF;
import static com.segwanbiseo.server.domain.tax.calculator.Fixtures.adult;
import static com.segwanbiseo.server.domain.tax.calculator.Fixtures.age;
import static com.segwanbiseo.server.domain.tax.calculator.Fixtures.item;
import static java.math.BigDecimal.valueOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.CalculationRequest;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TravelerConditions;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeclarationScenario;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Disposition;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.CalculationResult;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ItemAssessment;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.LimitUsage;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleEvaluation;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleStatus;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * 7단계: 별도 한도(한도 여러 개 AND)와 면세 물품 선택 (ITEM_SELECTION)
 *
 * 물품 선택은 한도 안에 들어가는 물품 조합 중 세금이 가장 많이 줄어드는 조합을 면세하고, 고르지 못한 물품은
 * 통째로 남긴다 (초과분 과세처럼 물품을 쪼개지 않는다).
 */
class SeparateLimitCalculationTest {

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

    private static void assertTotals(CalculationResult result, long selfReported, long undeclared) {
        assertThat(total(result, DeclarationScenario.SELF_REPORTED)).isEqualByComparingTo(valueOf(selfReported));
        assertThat(total(result, DeclarationScenario.UNDECLARED)).isEqualByComparingTo(valueOf(undeclared));
    }

    @Nested
    @DisplayName("한국형 주류 별도 한도 (2L 그리고 USD 400, 병 수 제한 없음)")
    class KoreaLiquor {

        private final PolicySnapshot policy = Fixtures.krWithLiquor(Disposition.TAXABLE);

        @Test
        @DisplayName("500ml 3병 USD 300 은 병 수와 관계없이 두 한도 모두 이내다")
        void within() {
            CalculationResult result = calculate(policy, adult(),
                item(1, ItemCategory.LIQUOR).sub("SPIRITS").quantity(3).volume(500).usd("300").build());

            RuleEvaluation liquor = rule(result, "KR_LIQUOR");
            assertThat(liquor.status()).isEqualTo(RuleStatus.WITHIN);
            // 리터 한도는 기준 단위(ml)로 바꿔 보고한다
            assertThat(liquor.buckets().getFirst().limits()).extracting(LimitUsage::limit)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(valueOf(2000), valueOf(400));
            assertThat(liquor.buckets().getFirst().limits()).extracting(LimitUsage::used)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(valueOf(1500), valueOf(300));
            assertThat(liquor.approximate()).isFalse();
            assertTotals(result, 0, 0);
        }

        @Test
        @DisplayName("용량 한도만 넘으면 2L 안에 드는 병까지 면세한다")
        void volumeBound() {
            CalculationResult result = calculate(policy, adult(),
                item(1, ItemCategory.LIQUOR).sub("SPIRITS").quantity(3).volume(1000).usd("90").build());

            assertThat(rule(result, "KR_LIQUOR").status()).isEqualTo(RuleStatus.EXCEEDED);
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("42000");
        }

        @Test
        @DisplayName("금액 한도만 넘으면 USD 400 안에 드는 병까지 면세한다 (병을 쪼개 면세하지 않는다)")
        void amountBound() {
            CalculationResult result = calculate(policy, adult(),
                item(1, ItemCategory.LIQUOR).sub("SPIRITS").quantity(2).volume(700).usd("500").build());

            // 병당 USD 250: 한 병만 면세, 나머지 한 병은 통째로 과세
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("350000");
            assertThat(assessed(result, 1).exemptValue()).isEqualByComparingTo("350000");
        }

        @Test
        @DisplayName("한도를 넘으면 한도 안에 드는 병만 면세하고 나머지 병에 누적 과세한다")
        void cumulativeTaxOnExcessBottle() {
            CalculationResult result = calculate(policy, adult(),
                item(1, ItemCategory.LIQUOR).sub("SPIRITS").quantity(3).volume(1000).usd("450").build());

            ItemAssessment whisky = assessed(result, 1);
            assertThat(whisky.taxableValue()).isEqualByComparingTo("210000");
            // 관세 63,000 -> 주세 (210,000 + 63,000) x 72% = 196,560 -> 교육세 58,968 -> 부가세 52,852.8
            assertThat(whisky.taxComponents().get("CUSTOMS")).isEqualByComparingTo("63000");
            assertThat(whisky.taxComponents().get("LIQUOR_TAX")).isEqualByComparingTo("196560");
            assertThat(whisky.taxComponents().get("EDUCATION_TAX")).isEqualByComparingTo("58968");
            assertThat(whisky.taxComponents().get("VAT")).isEqualByComparingTo("52852.8");
            assertThat(whisky.itemTax()).isEqualByComparingTo("371380.8");
            // 자진신고: 관세 30% 감면 18,900 / 미신고: 40% 가산
            assertTotals(result, 352_480, 519_933);
            // 주류 초과분은 기본 한도로 넘어가지 않는다 (onExcess = TAXABLE)
            assertThat(rule(result, "KR_GENERAL").status()).isEqualTo(RuleStatus.NO_ITEMS);
        }

        @Test
        @DisplayName("면세할 병은 세금이 가장 많이 줄어드는 조합으로 고른다")
        void selectsMostFavorableBottles() {
            CalculationResult result = calculate(policy, adult(),
                item(1, ItemCategory.LIQUOR).sub("SPIRITS").volume(1000).usd("350").build(),
                item(2, ItemCategory.LIQUOR).sub("WINE").quantity(2).volume(750).usd("60").build());

            // 위스키 + 와인 1병 = 1,750ml, USD 380. 와인 2병을 더 담으면 2L 초과
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("0");
            ItemAssessment wine = assessed(result, 2);
            assertThat(wine.taxableValue()).isEqualByComparingTo("42000");
            // 관세 12,600 + 주세 (42,000 + 12,600) x 30% = 16,380 + 교육세 4,914 + 부가세 7,589.4
            assertThat(wine.taxComponents().get("LIQUOR_TAX")).isEqualByComparingTo("16380");
            assertThat(wine.itemTax()).isEqualByComparingTo("41483.4");
            assertTotals(result, 37_703, 58_076);
        }

        @Test
        @DisplayName("별도 한도 초과분을 기본 한도로 넘기는 정책이면 USD 800 공제를 받는다")
        void excessCarriesToGeneral() {
            CalculationResult result = calculate(Fixtures.krWithLiquor(Disposition.NEXT_RULES), adult(),
                item(1, ItemCategory.LIQUOR).sub("SPIRITS").quantity(3).volume(1000).usd("450").build(),
                item(2, ItemCategory.GENERAL).usd("500").build());

            assertThat(rule(result, "KR_GENERAL").buckets().getFirst().limits().getFirst().used())
                .isEqualByComparingTo("650");
            assertThat(assessed(result, 1).exemptedByRules()).containsExactly("KR_LIQUOR", "KR_GENERAL");
            assertTotals(result, 0, 0);
        }

        @Test
        @DisplayName("용량이 없으면 그 병은 면세하지 않고 필요한 입력을 알려준다")
        void missingVolume() {
            CalculationResult result = calculate(policy, adult(),
                item(1, ItemCategory.LIQUOR).sub("SPIRITS").usd("100").build());

            RuleEvaluation liquor = rule(result, "KR_LIQUOR");
            assertThat(liquor.status()).isEqualTo(RuleStatus.INDETERMINATE);
            assertThat(liquor.missingInputs()).containsExactly("volumeMl");
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("140000");
            assertThat(result.indeterminate()).isTrue();
        }
    }

    @Nested
    @DisplayName("일본형 물품 선택 (20만 엔, 주류 3병)")
    class Japan {

        private final PolicySnapshot policy = Fixtures.jp();

        @Test
        @DisplayName("20만 엔 안에 드는 조합 중 세금이 가장 많이 줄어드는 조합을 면세한다")
        void bestCombination() {
            CalculationResult result = calculate(policy, adult(),
                item(1, ItemCategory.GENERAL).amount("150000").build(),
                item(2, ItemCategory.GENERAL).amount("100000").build(),
                item(3, ItemCategory.GENERAL).amount("30000").build());

            // 150,000 + 30,000 = 180,000 면세, 시계 100,000 만 과세
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("0");
            assertThat(assessed(result, 2).taxableValue()).isEqualByComparingTo("100000");
            assertThat(assessed(result, 3).taxableValue()).isEqualByComparingTo("0");
            assertThat(total(result, DeclarationScenario.SELF_REPORTED)).isEqualByComparingTo("15000");
            assertThat(rule(result, "JP_GENERAL").approximate()).isFalse();
        }

        @Test
        @DisplayName("비싼 물품부터 담는 방식보다 유리한 조합을 찾는다")
        void beatsGreedy() {
            CalculationResult result = calculate(policy, adult(),
                item(1, ItemCategory.GENERAL).amount("150000").build(),
                item(2, ItemCategory.GENERAL).amount("200000").quantity(2).build());

            // 비싼 순서로 담으면 150,000 만 면세(과세 200,000)지만, 100,000 x 2 를 면세하면 과세 150,000
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("150000");
            assertThat(assessed(result, 2).taxableValue()).isEqualByComparingTo("0");
            assertThat(total(result, DeclarationScenario.SELF_REPORTED)).isEqualByComparingTo("22500");
        }

        @Test
        @DisplayName("한도보다 비싼 물품 하나는 전액 과세한다")
        void singleExpensiveItem() {
            CalculationResult result = calculate(policy, adult(),
                item(1, ItemCategory.GENERAL).amount("250000").build(),
                item(2, ItemCategory.GENERAL).amount("20000").build());

            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("250000");
            assertThat(assessed(result, 2).taxableValue()).isEqualByComparingTo("0");
            assertThat(total(result, DeclarationScenario.SELF_REPORTED)).isEqualByComparingTo("37500");
        }

        @Test
        @DisplayName("병 단위 한도는 병당 기준 용량으로 환산해 비교한다 (760ml x 3 = 2,280ml)")
        void bottleLimit() {
            CalculationResult result = calculate(policy, adult(),
                item(1, ItemCategory.LIQUOR).sub("WINE").quantity(4).volume(750).amount("6000").build());

            LimitUsage usage = rule(result, "JP_LIQUOR").buckets().getFirst().limits().getFirst();
            assertThat(usage.limit()).isEqualByComparingTo("2280");
            assertThat(usage.used()).isEqualByComparingTo("3000");
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("1500");
            // 넘는 1병 0.75 L x 200 엔
            assertThat(total(result, DeclarationScenario.SELF_REPORTED)).isEqualByComparingTo("150");
        }

        @Test
        @DisplayName("크기가 다른 병은 세금이 큰 병을 면세하는 조합을 고른다")
        void mixedBottles() {
            CalculationResult result = calculate(policy, adult(),
                item(1, ItemCategory.LIQUOR).sub("WINE").volume(1000).amount("3000").build(),
                item(2, ItemCategory.LIQUOR).sub("WINE").quantity(2).volume(700).amount("4000").build());

            // 1,000 + 700 = 1,700ml 면세. 700ml 1병을 더 담으면 2,400ml 로 초과
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("0");
            assertThat(assessed(result, 2).taxableValue()).isEqualByComparingTo("2000");
            // 리터당 정액이라 큰 병(200 엔)을 면세하는 쪽이 유리. 남는 700ml 1병 = 140 엔
            assertThat(total(result, DeclarationScenario.SELF_REPORTED)).isEqualByComparingTo("140");
        }

        @Test
        @DisplayName("주류와 일반 품목 한도는 서로 섞이지 않는다")
        void separateFromGeneral() {
            CalculationResult result = calculate(policy, adult(),
                item(1, ItemCategory.LIQUOR).sub("WINE").quantity(4).volume(750).amount("6000").build(),
                item(2, ItemCategory.GENERAL).amount("190000").build());

            assertThat(rule(result, "JP_GENERAL").buckets().getFirst().limits().getFirst().used())
                .isEqualByComparingTo("190000");
            assertThat(assessed(result, 2).taxableValue()).isEqualByComparingTo("0");
            assertThat(assessed(result, 1).taxableValue()).isEqualByComparingTo("1500");
        }

        @Test
        @DisplayName("20세 미만은 주류 면세를 받지 못한다")
        void minor() {
            CalculationResult result = calculate(policy, age(19),
                item(1, ItemCategory.LIQUOR).sub("WINE").volume(750).amount("1500").build());

            assertThat(rule(result, "JP_LIQUOR").status()).isEqualTo(RuleStatus.INELIGIBLE);
            assertThat(total(result, DeclarationScenario.SELF_REPORTED)).isEqualByComparingTo("150");
        }
    }
}
