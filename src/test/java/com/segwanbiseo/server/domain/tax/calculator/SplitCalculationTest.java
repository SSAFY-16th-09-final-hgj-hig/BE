package com.segwanbiseo.server.domain.tax.calculator;

import static com.segwanbiseo.server.domain.tax.calculator.Fixtures.SELF;
import static com.segwanbiseo.server.domain.tax.calculator.Fixtures.item;
import static java.math.BigDecimal.valueOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.CalculationRequest;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AggregationScope;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceLimit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceUnit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Comparison;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeclarationScenario;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeductionOrder;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Disposition;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ItemSelector;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RoundingRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxationMode;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.CalculationResult;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RecipientShare;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ScenarioSplit;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 5단계: 신고 상황별 최종 세액을 수취자별로 분배 (FN-23, D4)
 */
class SplitCalculationTest {

    private static final long FRIEND = 20L;
    private static final long PARENT = 30L;

    private final TaxCalculator calculator = TaxCalculator.withDefaults();

    private CalculationResult calculate(PolicySnapshot policy, TaxableItem... items) {
        return calculator.calculate(new CalculationRequest(policy, null, List.of(items), SELF));
    }

    /**
     * 한도 0, 간이세율 15%, 조정 없음, 한도·세금 통화가 같은 정책 (분배 계산만 보기 위한 정책)
     */
    private static PolicySnapshot noAllowance(int roundingScale) {
        AllowanceRule none = new AllowanceRule("GENERAL", 10, ItemSelector.all(),
            List.of(AllowanceLimit.of(AllowanceUnit.AMOUNT, BigDecimal.ZERO)), AggregationScope.SELECTOR,
            Comparison.LTE, TaxationMode.EXCESS_ONLY, Disposition.TAXABLE, Disposition.TAXABLE, List.of());
        return new PolicySnapshot("XX", Set.of(), "KRW", "KRW", new RoundingRule(roundingScale, RoundingMode.DOWN),
            DeductionOrder.HIGHEST_RATE_FIRST, List.of(none),
            List.of(TaxStep.rate("SIMPLE", 10, ItemSelector.all(), new BigDecimal("0.15"))), List.of());
    }

    private static ScenarioSplit split(CalculationResult result, DeclarationScenario scenario) {
        return result.splits().stream().filter(s -> s.scenario() == scenario).findFirst().orElseThrow();
    }

    private static RecipientShare share(ScenarioSplit split, long recipientId) {
        return split.shares().stream().filter(s -> s.recipientId() == recipientId).findFirst().orElseThrow();
    }

    private static BigDecimal total(CalculationResult result, DeclarationScenario scenario) {
        return result.scenarios().stream().filter(s -> s.scenario() == scenario).findFirst().orElseThrow().total();
    }

    private static BigDecimal sum(ScenarioSplit split) {
        return split.shares().stream().map(RecipientShare::taxShare).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Test
    @DisplayName("과세 대상 비율로 나누고 내림으로 남은 끝전은 본인에게 몰아 합계를 맞춘다")
    void remainderGoesToSelf() {
        CalculationResult result = calculate(noAllowance(0),
            item(1, ItemCategory.GENERAL).recipient(SELF).amount("333").build(),
            item(2, ItemCategory.GENERAL).recipient(FRIEND).amount("333").build(),
            item(3, ItemCategory.GENERAL).recipient(PARENT).amount("333").build());

        ScenarioSplit split = split(result, DeclarationScenario.SELF_REPORTED);
        // 999 x 15% = 149.85 -> 149. 1/3 씩 49.66 -> 49, 끝전 2 는 본인
        assertThat(split.shares()).extracting(RecipientShare::recipientId).containsExactly(SELF, FRIEND, PARENT);
        assertThat(split.shares()).extracting(RecipientShare::taxShare)
            .usingElementComparator(BigDecimal::compareTo)
            .containsExactly(valueOf(51), valueOf(49), valueOf(49));
        assertThat(sum(split)).isEqualByComparingTo(total(result, DeclarationScenario.SELF_REPORTED));
    }

    @Test
    @DisplayName("청구 금액 = 수취자 품목 합계(면세분 포함) + 분담 세액")
    void billingAmount() {
        CalculationResult result = calculate(noAllowance(0),
            item(1, ItemCategory.GENERAL).recipient(SELF).amount("333").build(),
            item(2, ItemCategory.GENERAL).recipient(FRIEND).amount("333").build(),
            item(3, ItemCategory.GENERAL).recipient(PARENT).amount("333").build());

        RecipientShare self = share(split(result, DeclarationScenario.SELF_REPORTED), SELF);
        assertThat(self.itemTotal()).isEqualByComparingTo("333");
        assertThat(self.billingAmount()).isEqualByComparingTo("384");
    }

    @Test
    @DisplayName("한 수취자의 품목 여러 개는 합쳐서 분배한다")
    void groupsByRecipient() {
        CalculationResult result = calculate(noAllowance(0),
            item(1, ItemCategory.GENERAL).recipient(FRIEND).amount("100").build(),
            item(2, ItemCategory.GENERAL).recipient(FRIEND).amount("200").build(),
            item(3, ItemCategory.GENERAL).recipient(SELF).amount("100").build());

        ScenarioSplit split = split(result, DeclarationScenario.SELF_REPORTED);
        assertThat(split.shares()).hasSize(2);
        // 400 x 15% = 60 / 친구 300 비율 45, 본인 15
        assertThat(share(split, FRIEND).taxableValue()).isEqualByComparingTo("300");
        assertThat(share(split, FRIEND).taxShare()).isEqualByComparingTo("45");
        assertThat(share(split, SELF).taxShare()).isEqualByComparingTo("15");
    }

    @Test
    @DisplayName("공제로 전부 면세된 수취자는 세금을 나눠 내지 않는다")
    void exemptRecipientPaysNothing() {
        CalculationResult result = calculate(Fixtures.kr(),
            item(1, ItemCategory.GENERAL).taxClass("CLOTHING").recipient(FRIEND).usd("400").build(),
            item(2, ItemCategory.GENERAL).recipient(SELF).usd("600").build());

        ScenarioSplit split = split(result, DeclarationScenario.SELF_REPORTED);
        assertThat(share(split, FRIEND).taxShare()).isEqualByComparingTo("0");
        assertThat(share(split, FRIEND).billingAmount()).isEqualByComparingTo("560000");
        assertThat(share(split, SELF).taxShare()).isEqualByComparingTo("29400");
    }

    @Test
    @DisplayName("본인 품목이 없어도 본인은 첫 줄에 들어가고, 세금은 품목 주인이 낸다")
    void selfWithoutItems() {
        CalculationResult result = calculate(Fixtures.kr(),
            item(1, ItemCategory.GENERAL).recipient(FRIEND).usd("1000").build());

        ScenarioSplit split = split(result, DeclarationScenario.SELF_REPORTED);
        assertThat(split.shares()).extracting(RecipientShare::recipientId).containsExactly(SELF, FRIEND);
        assertThat(share(split, SELF).itemTotal()).isEqualByComparingTo("0");
        assertThat(share(split, SELF).taxShare()).isEqualByComparingTo("0");
        assertThat(share(split, FRIEND).taxShare()).isEqualByComparingTo("29400");
    }

    @Test
    @DisplayName("신고 상황마다 그 상황의 최종 세액을 따로 분배한다")
    void perScenario() {
        CalculationResult result = calculate(Fixtures.kr(),
            item(1, ItemCategory.GENERAL).recipient(SELF).usd("700").build(),
            item(2, ItemCategory.GENERAL).recipient(FRIEND).usd("700").build());

        assertThat(result.splits()).extracting(ScenarioSplit::scenario)
            .containsExactly(DeclarationScenario.SELF_REPORTED, DeclarationScenario.UNDECLARED);
        for (DeclarationScenario scenario : List.of(DeclarationScenario.SELF_REPORTED, DeclarationScenario.UNDECLARED)) {
            assertThat(sum(split(result, scenario))).isEqualByComparingTo(total(result, scenario));
        }
        // 세율이 같으면 입력 순서로 공제 -> 본인 700 전부, 친구 700 중 100 공제, 친구 600 USD 과세
        // 600 USD = 840,000 x 15% = 126,000 / 미신고 176,400 을 과세 대상이 있는 친구가 전부 부담
        assertThat(share(split(result, DeclarationScenario.UNDECLARED), FRIEND).taxShare())
            .isEqualByComparingTo("176400");
        assertThat(share(split(result, DeclarationScenario.UNDECLARED), SELF).taxShare())
            .isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("절사 단위가 10원이면 분담 세액도 10원 단위로 나눈다")
    void tenWonUnit() {
        CalculationResult result = calculate(noAllowance(-1),
            item(1, ItemCategory.GENERAL).recipient(SELF).amount("333").build(),
            item(2, ItemCategory.GENERAL).recipient(FRIEND).amount("333").build());

        ScenarioSplit split = split(result, DeclarationScenario.SELF_REPORTED);
        // 666 x 15% = 99.9 -> 90 / 절반 45 -> 40, 끝전 10 은 본인
        assertThat(share(split, FRIEND).taxShare()).isEqualByComparingTo("40");
        assertThat(share(split, SELF).taxShare()).isEqualByComparingTo("50");
    }

    @Test
    @DisplayName("품목이 없으면 본인 한 줄만 0 으로 돌려준다")
    void noItems() {
        CalculationResult result = calculate(Fixtures.kr());

        ScenarioSplit split = split(result, DeclarationScenario.SELF_REPORTED);
        assertThat(split.shares()).hasSize(1);
        assertThat(split.shares().getFirst().taxShare()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("품목도 본인 수취자도 없으면 분배 결과는 비어 있다")
    void noSelfRecipient() {
        CalculationResult result = calculator.calculate(new CalculationRequest(Fixtures.kr(), null, List.of(), null));

        assertThat(result.splits()).isEmpty();
    }
}
