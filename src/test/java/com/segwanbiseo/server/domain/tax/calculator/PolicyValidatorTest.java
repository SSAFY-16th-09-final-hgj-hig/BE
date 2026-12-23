package com.segwanbiseo.server.domain.tax.calculator;

import static java.math.BigDecimal.valueOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.CalculationRequest;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AdjustmentStage;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AdjustmentType;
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
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxAdjustment;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStepType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxTier;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxationMode;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TierScope;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class PolicyValidatorTest {

    private static final long SELF = 1L;

    private final PolicyValidator validator = new PolicyValidator(EngineCapabilities.all());

    private static AllowanceRule general(TaxationMode mode, AllowanceLimit... limits) {
        return new AllowanceRule("GENERAL", 10, ItemSelector.all(), List.of(limits), AggregationScope.SELECTOR,
            Comparison.LTE, mode, Disposition.TAXABLE, Disposition.TAXABLE, List.of());
    }

    private static PolicySnapshot policy(List<AllowanceRule> rules, List<TaxStep> steps, List<TaxAdjustment> adjustments) {
        return new PolicySnapshot("KR", Set.of("KR"), "USD", "KRW", new RoundingRule(0, RoundingMode.DOWN),
            DeductionOrder.HIGHEST_RATE_FIRST, rules, steps, adjustments);
    }

    private static TaxableItem item(Long id, int quantity, String amount) {
        BigDecimal value = amount == null ? null : new BigDecimal(amount);
        return new TaxableItem(id, SELF, ItemCategory.GENERAL, null, null, null, quantity, value, value, null, null,
            null, null);
    }

    private void validate(PolicySnapshot policy, List<TaxableItem> items) {
        validator.validate(new CalculationRequest(policy, null, items, SELF));
    }

    @Test
    @DisplayName("한국형 정책(한도·누적 과세·감면·가산)은 통과한다")
    void validPolicy() {
        PolicySnapshot policy = policy(
            List.of(general(TaxationMode.EXCESS_ONLY, AllowanceLimit.of(AllowanceUnit.AMOUNT, valueOf(800)))),
            List.of(
                TaxStep.rate("CUSTOMS", 10, ItemSelector.of(ItemCategory.LIQUOR), new BigDecimal("0.30")),
                TaxStep.rate("LIQUOR_TAX", 20, ItemSelector.of(ItemCategory.LIQUOR), new BigDecimal("0.72"),
                    TaxStep.BASE, "CUSTOMS")),
            List.of(new TaxAdjustment("REDUCTION", 10, Set.of(DeclarationScenario.SELF_REPORTED),
                AdjustmentType.REDUCTION, List.of("CUSTOMS"), new BigDecimal("0.30"), valueOf(200_000), null)));

        assertThatCode(() -> validate(policy, List.of(item(1L, 1, "100")))).doesNotThrowAnyException();
    }

    @Nested
    @DisplayName("한도 규칙")
    class Rules {

        @Test
        @DisplayName("초과분 과세는 한도가 하나여야 한다 (여러 한도의 초과분은 정의되지 않음)")
        void excessOnlyNeedsSingleLimit() {
            PolicySnapshot policy = policy(List.of(general(TaxationMode.EXCESS_ONLY,
                AllowanceLimit.of(AllowanceUnit.AMOUNT, BigDecimal.TEN), AllowanceLimit.of(AllowanceUnit.LITER, BigDecimal.ONE))),
                List.of(), List.of());

            assertThatThrownBy(() -> validate(policy, List.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("한도가 하나");
        }

        @Test
        @DisplayName("물품 선택 방식은 한도를 여러 개(AND) 가질 수 있다")
        void itemSelectionAllowsMultipleLimits() {
            PolicySnapshot policy = policy(List.of(general(TaxationMode.ITEM_SELECTION,
                AllowanceLimit.of(AllowanceUnit.LITER, valueOf(2)), AllowanceLimit.of(AllowanceUnit.AMOUNT, valueOf(400)))),
                List.of(), List.of());

            assertThatCode(() -> validate(policy, List.of())).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("병·온스 단위는 기준 크기(ml)가 있어야 한다")
        void bottleNeedsSize() {
            PolicySnapshot policy = policy(List.of(general(TaxationMode.ITEM_SELECTION,
                new AllowanceLimit(AllowanceUnit.BOTTLE, valueOf(3), null, null))), List.of(), List.of());

            assertThatThrownBy(() -> validate(policy, List.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("기준 크기");
        }

        @Test
        @DisplayName("환산 단위는 환산 기준이 있어야 한다")
        void equivalentNeedsMapping() {
            PolicySnapshot policy = policy(List.of(general(TaxationMode.ITEM_SELECTION,
                new AllowanceLimit(AllowanceUnit.EQUIVALENT, valueOf(200), null, null))), List.of(), List.of());

            assertThatThrownBy(() -> validate(policy, List.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("환산 기준");
        }

        @Test
        @DisplayName("한도가 없는 규칙은 거부한다")
        void requiresLimit() {
            PolicySnapshot policy = policy(List.of(general(TaxationMode.CATEGORY_FULL)), List.of(), List.of());

            assertThatThrownBy(() -> validate(policy, List.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("한도가 없습니다");
        }
    }

    @Nested
    @DisplayName("세금 단계")
    class Steps {

        @Test
        @DisplayName("기준 항목은 앞 단계에 있어야 한다")
        void referencesMustComeFirst() {
            PolicySnapshot policy = policy(List.of(), List.of(
                TaxStep.rate("A", 10, ItemSelector.all(), BigDecimal.ONE, "B"),
                TaxStep.rate("B", 20, ItemSelector.all(), BigDecimal.ONE)), List.of());

            assertThatThrownBy(() -> validate(policy, List.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("앞 단계");
        }

        @Test
        @DisplayName("구간 경계는 오름차순이고 끝 구간은 마지막이어야 한다")
        void tiersMustAscend() {
            PolicySnapshot policy = policy(List.of(), List.of(TaxStep.tiered("DUTY", 10, ItemSelector.all(), List.of(
                new TaxTier(null, new BigDecimal("0.10")), new TaxTier(valueOf(1000), new BigDecimal("0.03"))))),
                List.of());

            assertThatThrownBy(() -> validate(policy, List.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("마지막");
        }

        @Test
        @DisplayName("BASE 는 세금 항목 이름으로 쓸 수 없다")
        void reservedComponentName() {
            PolicySnapshot policy = policy(List.of(),
                List.of(TaxStep.rate(TaxStep.BASE, 10, ItemSelector.all(), BigDecimal.ONE)), List.of());

            assertThatThrownBy(() -> validate(policy, List.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("이름");
        }
    }

    @Test
    @DisplayName("조정은 있는 세금 항목만 기준으로 쓸 수 있다")
    void adjustmentReferencesExistingComponent() {
        PolicySnapshot policy = policy(List.of(), List.of(), List.of(new TaxAdjustment("REDUCTION", 10,
            Set.of(DeclarationScenario.SELF_REPORTED), AdjustmentType.REDUCTION, List.of("CUSTOMS"),
            new BigDecimal("0.30"), null, null)));

        assertThatThrownBy(() -> validate(policy, List.of()))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("없는 세금 항목");
    }

    @Test
    void 다음_세금_계산_전에는_특정_항목의_감면만_적용할_수_있다() {
        List<TaxStep> steps = List.of(TaxStep.rate("CUSTOMS", 10, ItemSelector.all(), new BigDecimal("0.10")));
        TaxAdjustment surcharge = new TaxAdjustment("PENALTY", 10, Set.of(DeclarationScenario.UNDECLARED),
            AdjustmentType.SURCHARGE, List.of("CUSTOMS"), new BigDecimal("0.40"), null, null);
        TaxAdjustment totalReduction = new TaxAdjustment("REDUCTION", 10, Set.of(DeclarationScenario.SELF_REPORTED),
            AdjustmentType.REDUCTION, List.of(TaxAdjustment.TOTAL), new BigDecimal("0.30"), null, null);

        for (TaxAdjustment adjustment : List.of(surcharge, totalReduction)) {
            PolicySnapshot policy = policy(List.of(), steps,
                List.of(adjustment.withStage(AdjustmentStage.BEFORE_NEXT_TAXES)));

            assertThatThrownBy(() -> validate(policy, List.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("다음 세금 계산 전");
        }
    }

    @Test
    void 물품별_구간_세율은_과세_대상_금액만_기준으로_쓸_수_있다() {
        TaxStep customs = TaxStep.rate("CUSTOMS", 10, ItemSelector.all(), new BigDecimal("0.10"));
        TaxStep tiered = new TaxStep("LUXURY", 20, ItemSelector.all(), TaxStepType.TIERED, List.of("CUSTOMS"), null,
            List.of(new TaxTier(null, new BigDecimal("0.45"))), TierScope.UNIT, null, null, null);

        assertThatThrownBy(() -> validate(policy(List.of(), List.of(customs, tiered), List.of()), List.of()))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("BASE");
    }

    @Test
    void 하나만_쓰는_규칙은_적용_순서가_같아야_하고_전체_과세를_쓸_수_없다() {
        AllowanceRule first = general(TaxationMode.ITEM_SELECTION, AllowanceLimit.of(AllowanceUnit.PIECE, valueOf(200)))
            .withExclusiveGroup("TOBACCO");
        AllowanceRule later = new AllowanceRule("LATER", 20, first.selector(), first.limits(), first.scope(),
            first.comparison(), first.mode(), first.onExcess(), first.onIneligible(), List.of(), "TOBACCO");
        AllowanceRule allFull = general(TaxationMode.ALL_FULL, AllowanceLimit.of(AllowanceUnit.PIECE, valueOf(200)))
            .withExclusiveGroup("TOBACCO");

        assertThatThrownBy(() -> validate(policy(List.of(first, later), List.of(), List.of()), List.of()))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("적용 순서가 같아야");
        assertThatThrownBy(() -> validate(policy(List.of(allFull), List.of(), List.of()), List.of()))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("ALL_FULL");
    }

    @Nested
    @DisplayName("품목 입력")
    class Items {

        private final PolicySnapshot policy = policy(List.of(), List.of(), List.of());

        @Test
        @DisplayName("품목 ID 중복, 수량 0, 금액 누락을 한 번에 모두 알려 준다")
        void collectsAllErrors() {
            assertThatThrownBy(() -> validate(policy, List.of(item(1L, 1, "10"), item(1L, 0, null))))
                .isInstanceOf(IllegalArgumentException.class)
                .satisfies(e -> assertThat(e.getMessage())
                    .contains("중복").contains("수량은 1 이상").contains("금액이 올바르지 않습니다"));
        }

        @Test
        @DisplayName("품목이 있으면 본인 수취자 ID가 필요하다 (분배 끝전을 받을 사람)")
        void requiresSelfRecipient() {
            CalculationRequest request = new CalculationRequest(policy, null, List.of(item(1L, 1, "10")), null);

            assertThatThrownBy(() -> validator.validate(request))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("본인 수취자");
        }
    }

    @Test
    @DisplayName("기준 단위 환산: 일본 주류 3병(병당 760ml) = 2,280ml")
    void bottleBaseValue() {
        AllowanceLimit limit = new AllowanceLimit(AllowanceUnit.BOTTLE, valueOf(3), valueOf(760), null);

        assertThat(limit.baseValue()).isEqualByComparingTo("2280");
        assertThat(AllowanceLimit.of(AllowanceUnit.LITER, valueOf(2)).baseValue()).isEqualByComparingTo("2000");
    }
}
