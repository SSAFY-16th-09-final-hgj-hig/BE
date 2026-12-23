package com.segwanbiseo.server.domain.tax.calculator;

import static com.segwanbiseo.server.domain.tax.calculator.Fixtures.SELF;
import static java.math.BigDecimal.valueOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.policy.seed.PolicySeedReader;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.CalculationRequest;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AdjustmentType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeclarationScenario;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxAdjustment;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.AppliedAdjustment;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.CalculationResult;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ScenarioTax;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 2027-07-01 시행 관세법 제40조: 담배소비세와 지방교육세를 뺀 세액이 1만 원 미만이면 그 세액만 징수하지 않는다.
 * 하반기 정책 파일은 아직 없으므로, 등록한 2026년 정책에서 소액 미징수의 기준만 바꿔 계산한다. 1 USD = 1,337.88 KRW
 */
class MinimumTaxByComponentTest {

    private static final BigDecimal KRW_PER_USD = new BigDecimal("1337.88");
    private static final List<String> EXCEPT_TOBACCO_LOCAL_TAXES =
        List.of("SIMPLE", "CUSTOMS", "LIQUOR_TAX", "EXCISE", "EDUCATION_TAX", "VAT");

    private static final PolicySnapshot CURRENT = new PolicySeedReader().readAll().stream()
        .filter(seed -> seed.key().equals("KR-2026-04")).findFirst().orElseThrow().toSnapshot();
    private static final PolicySnapshot REVISED = withMinimumBase(EXCEPT_TOBACCO_LOCAL_TAXES);

    private final TaxCalculator calculator = TaxCalculator.withDefaults();

    // 11갑 중 1갑 과세: 관세 1,870 + 개별소비세 590 + 부가세 910 = 3,370 / 담배소비세 1,000 + 지방교육세 430 = 1,430
    @Test
    void 담배는_다른_세금이_만원_미만이어도_담배소비세와_지방교육세를_납부한다() {
        ScenarioTax before = calculate(CURRENT, DeclarationScenario.SELF_REPORTED, packs(11));
        ScenarioTax after = calculate(REVISED, DeclarationScenario.SELF_REPORTED, packs(11));

        assertThat(before.estimatedTotal()).isEqualByComparingTo("4800");
        assertThat(before.total()).isEqualByComparingTo("0");
        assertThat(after.estimatedTotal()).isEqualByComparingTo("4800");
        assertThat(after.total()).isEqualByComparingTo("1430");
        assertThat(after.waived()).isTrue();
        assertThat(minimum(after).base()).isEqualByComparingTo("3370");
        assertThat(minimum(after).amount()).isEqualByComparingTo("-3370");
    }

    // 미신고 가산세도 항목마다 40% 씩 붙는다: 4,250 x 1.4 = 5,950 은 면제, 1,430 x 1.4 = 2,002 는 납부
    @Test
    void 미신고_가산세는_면제하는_세금과_납부하는_세금에_나눠_붙는다() {
        ScenarioTax tax = calculate(REVISED, DeclarationScenario.UNDECLARED, packs(11));

        assertThat(tax.estimatedTotal()).isEqualByComparingTo("7950");
        assertThat(minimum(tax).base()).isEqualByComparingTo("5950");
        assertThat(tax.total()).isEqualByComparingTo("2000");
    }

    // 담배소비세·지방교육세를 뺀 세금 8,260원은 만 원 미만이지만, 가산세를 더하면 11,564원이다
    @Test
    void 가산세를_더해_만원_이상이면_모두_납부한다() {
        TaxableItem[] items = {packs(11), general("820")};

        assertThat(calculate(REVISED, DeclarationScenario.SELF_REPORTED, items).total()).isEqualByComparingTo("1430");
        ScenarioTax undeclared = calculate(REVISED, DeclarationScenario.UNDECLARED, items);
        assertThat(minimum(undeclared).base()).isEqualByComparingTo("11560");
        assertThat(undeclared.total()).isEqualByComparingTo("13560");
        assertThat(undeclared.waived()).isFalse();
    }

    @Test
    void 담배가_없으면_지금과_결과가_같다() {
        for (String usd : List.of("800", "870", "872", "1000")) {
            for (DeclarationScenario scenario : DeclarationScenario.values()) {
                assertThat(calculate(REVISED, scenario, general(usd)).total())
                    .isEqualByComparingTo(calculate(CURRENT, scenario, general(usd)).total());
            }
        }
    }

    @Test
    void 수취자별_분담_세액의_합은_일부_면제_후_납부액과_같다() {
        CalculationResult result = result(REVISED, packs(11), general("820"));

        assertThat(result.splits()).allSatisfy(split -> {
            BigDecimal shares = split.shares().stream().map(share -> share.taxShare())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            assertThat(shares).isEqualByComparingTo(scenario(result, split.scenario()).total());
        });
    }

    private static PolicySnapshot withMinimumBase(List<String> baseRefs) {
        List<TaxAdjustment> adjustments = CURRENT.adjustments().stream()
            .map(old -> old.type() != AdjustmentType.WAIVE_BELOW ? old
                : new TaxAdjustment(old.code(), old.order(), old.scenarios(), old.type(), baseRefs, old.rate(),
                    old.cap(), old.threshold(), old.stage()))
            .toList();
        return new PolicySnapshot(CURRENT.jurisdictionCode(), CURRENT.memberCountries(), CURRENT.limitCurrency(),
            CURRENT.taxCurrency(), CURRENT.rounding(), CURRENT.deductionOrder(), CURRENT.allowanceRules(),
            CURRENT.taxSteps(), adjustments);
    }

    private static TaxableItem packs(int quantity) {
        BigDecimal usd = valueOf(5L * quantity);
        return new TaxableItem(1L, SELF, ItemCategory.TOBACCO, "CIGARETTE", null, null, quantity, usd,
            usd.multiply(KRW_PER_USD), null, null, valueOf(20), null, false);
    }

    private static TaxableItem general(String price) {
        BigDecimal usd = new BigDecimal(price);
        return new TaxableItem(2L, 2L, ItemCategory.GENERAL, null, null, "GENERAL", 1, usd,
            usd.multiply(KRW_PER_USD), null, null, null, null, false);
    }

    private CalculationResult result(PolicySnapshot policy, TaxableItem... items) {
        return calculator.calculate(new CalculationRequest(policy, Fixtures.adult(), List.of(items), SELF));
    }

    private ScenarioTax calculate(PolicySnapshot policy, DeclarationScenario scenario, TaxableItem... items) {
        return scenario(result(policy, items), scenario);
    }

    private static ScenarioTax scenario(CalculationResult result, DeclarationScenario scenario) {
        return result.scenarios().stream().filter(tax -> tax.scenario() == scenario).findFirst().orElseThrow();
    }

    private static AppliedAdjustment minimum(ScenarioTax tax) {
        return tax.adjustments().stream().filter(applied -> applied.type() == AdjustmentType.WAIVE_BELOW)
            .findFirst().orElseThrow();
    }
}
