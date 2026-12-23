package com.segwanbiseo.server.domain.tax.calculator;

import static java.math.BigDecimal.valueOf;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TravelerConditions;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AdjustmentType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AggregationScope;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceLimit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceUnit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Comparison;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ConditionType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeclarationScenario;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeductionOrder;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Disposition;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Equivalence;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ItemSelector;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.MeasureBasis;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RoundingRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RuleCondition;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxAdjustment;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxationMode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 계산기 테스트용 정책·품목. 정책 숫자는 엔진 동작을 보이기 위한 테스트 데이터이며 공식 정책이 아니다
 * (공식 정책은 #24 시드에서 출처와 함께 관리한다).
 */
public final class Fixtures {

    static final long SELF = 10L;
    static final BigDecimal KRW_PER_USD = valueOf(1400);

    private Fixtures() {
    }

    /**
     * 한국형 기본 한도: 모든 품목 합계 USD 800, 초과분만 과세
     */
    static AllowanceRule krGeneral(Comparison comparison) {
        return new AllowanceRule("KR_GENERAL", 30, ItemSelector.all(),
            List.of(AllowanceLimit.of(AllowanceUnit.AMOUNT, valueOf(800))), AggregationScope.SELECTOR, comparison,
            TaxationMode.EXCESS_ONLY, Disposition.TAXABLE, Disposition.TAXABLE, List.of());
    }

    /**
     * 한국형 세금 단계
     * - 일반 품목·향수: 간이세율 15%, 의류는 18% (같은 SIMPLE 항목에서 더 구체적인 단계가 우선)
     * - 주류: 관세 30% -> 주세 (과세 가격 + 관세) x 72% (와인 30%) -> 교육세 주세 x 30%
     *   -> 부가세 (과세 가격 + 관세 + 주세 + 교육세) x 10%
     * - 담배: 궐련만 20개비당 594 원 정액 (시가 등은 세율을 넣지 않아 세율 미확보 경고 확인용으로 쓴다)
     */
    static List<TaxStep> krSteps() {
        ItemSelector liquor = ItemSelector.of(ItemCategory.LIQUOR);
        return List.of(
            TaxStep.rate("SIMPLE", 5, ItemSelector.of(ItemCategory.GENERAL, ItemCategory.PERFUME), new BigDecimal("0.15")),
            TaxStep.rate("SIMPLE", 5, ItemSelector.of(ItemCategory.GENERAL).withTaxClasses("CLOTHING"),
                new BigDecimal("0.18")),
            TaxStep.rate("CUSTOMS", 10, liquor, new BigDecimal("0.30")),
            TaxStep.rate("LIQUOR_TAX", 20, liquor, new BigDecimal("0.72"), TaxStep.BASE, "CUSTOMS"),
            TaxStep.rate("LIQUOR_TAX", 20, ItemSelector.of(ItemCategory.LIQUOR).withSubcategories("WINE"),
                new BigDecimal("0.30"), TaxStep.BASE, "CUSTOMS"),
            TaxStep.rate("EDUCATION_TAX", 30, liquor, new BigDecimal("0.30"), "LIQUOR_TAX"),
            TaxStep.rate("VAT", 40, liquor, new BigDecimal("0.10"), TaxStep.BASE, "CUSTOMS", "LIQUOR_TAX",
                "EDUCATION_TAX"),
            TaxStep.perUnit("TOBACCO_TAX", 10, ItemSelector.of(ItemCategory.TOBACCO).withSubcategories("CIGARETTE"),
                valueOf(594), MeasureBasis.PIECE, valueOf(20)));
    }

    /**
     * 한국형 조정
     * - 자진신고: 간이세율·관세 합계의 30% 감면, 상한 20만 원
     * - 미신고: 조정 전 전체 세액의 40% 가산
     */
    static List<TaxAdjustment> krAdjustments() {
        return List.of(
            new TaxAdjustment("SELF_REPORT_REDUCTION", 10, Set.of(DeclarationScenario.SELF_REPORTED),
                AdjustmentType.REDUCTION, List.of("SIMPLE", "CUSTOMS"), new BigDecimal("0.30"), valueOf(200_000), null),
            new TaxAdjustment("UNDECLARED_PENALTY", 20, Set.of(DeclarationScenario.UNDECLARED),
                AdjustmentType.SURCHARGE, List.of(TaxAdjustment.TOTAL), new BigDecimal("0.40"), null, null));
    }

    /**
     * 한국형 정책 (기본 한도 + 세금 단계 + 조정)
     *
     * @param roundingScale 0 = 1원 단위 절사, -1 = 10원 단위 절사
     */
    static PolicySnapshot kr(DeductionOrder deductionOrder, int roundingScale) {
        return new PolicySnapshot("KR", Set.of("KR"), "USD", "KRW", new RoundingRule(roundingScale, RoundingMode.DOWN),
            deductionOrder, List.of(krGeneral(Comparison.LTE)), krSteps(), krAdjustments());
    }

    /**
     * 한국형 주류 별도 한도: 2L 그리고 USD 400 (AND, 병 수 제한 없음), 19세 이상, 한도 안에 드는 병을 골라 면세
     *
     * @param onExcess 면세되지 않은 병을 바로 과세할지(TAXABLE), 기본 한도로 넘길지(NEXT_RULES)
     */
    static AllowanceRule krLiquor(Disposition onExcess) {
        return new AllowanceRule("KR_LIQUOR", 20, ItemSelector.of(ItemCategory.LIQUOR),
            List.of(AllowanceLimit.of(AllowanceUnit.LITER, valueOf(2)), AllowanceLimit.of(AllowanceUnit.AMOUNT, valueOf(400))),
            AggregationScope.SELECTOR, Comparison.LTE, TaxationMode.ITEM_SELECTION, onExcess, Disposition.TAXABLE,
            List.of(RuleCondition.of(ConditionType.MIN_AGE, 19)));
    }

    /**
     * 한국형 담배 한도: 환산 200 단위 (궐련 1개비 = 1, 시가 1개비 = 4, 파이프 담배 1g = 0.8), 19세 이상, 물품 선택
     */
    static AllowanceRule krTobacco() {
        AllowanceLimit equivalent = new AllowanceLimit(AllowanceUnit.EQUIVALENT, valueOf(200), null, Map.of(
            "CIGARETTE", new Equivalence(MeasureBasis.PIECE, BigDecimal.ONE),
            "CIGAR", new Equivalence(MeasureBasis.PIECE, valueOf(4)),
            "PIPE", new Equivalence(MeasureBasis.MASS_GRAM, new BigDecimal("0.8"))));
        return new AllowanceRule("KR_TOBACCO", 20, ItemSelector.of(ItemCategory.TOBACCO), List.of(equivalent),
            AggregationScope.SELECTOR, Comparison.LTE, TaxationMode.ITEM_SELECTION, Disposition.TAXABLE,
            Disposition.TAXABLE, List.of(RuleCondition.of(ConditionType.MIN_AGE, 19)));
    }

    /**
     * 한국형 전체: 주류·담배 별도 한도(초과분은 바로 과세) + 기본 한도
     */
    public static PolicySnapshot krFull() {
        return new PolicySnapshot("KR", Set.of("KR"), "USD", "KRW", new RoundingRule(0, RoundingMode.DOWN),
            DeductionOrder.HIGHEST_RATE_FIRST, List.of(krLiquor(Disposition.TAXABLE), krTobacco(),
            krGeneral(Comparison.LTE)), krSteps(), krAdjustments());
    }

    /**
     * 한국형 정책에 주류 별도 한도를 더한 것
     */
    static PolicySnapshot krWithLiquor(Disposition liquorExcess) {
        return new PolicySnapshot("KR", Set.of("KR"), "USD", "KRW", new RoundingRule(0, RoundingMode.DOWN),
            DeductionOrder.HIGHEST_RATE_FIRST, List.of(krLiquor(liquorExcess), krGeneral(Comparison.LTE)), krSteps(),
            krAdjustments());
    }

    /**
     * 일본형
     * - 소액 면세: 같은 품목(그룹 키) 합계 1만 엔 이하면 면세. 넘으면 그 품목은 소액 면세에서 빠져 기본 한도로 간다.
     * - 주류: 3병(병당 760ml로 환산), 20세 이상, 물품 선택. 넘는 병은 리터당 200 엔 정액
     * - 일반 품목: 20만 엔, 물품 선택. 넘는 물품은 15%
     *
     * @param smallItemComparison 소액 면세 기준 비교 (이하 / 미만)
     */
    static PolicySnapshot jp(Comparison smallItemComparison) {
        AllowanceRule small = new AllowanceRule("JP_SMALL_ITEM", 10, ItemSelector.of(ItemCategory.GENERAL),
            List.of(AllowanceLimit.of(AllowanceUnit.AMOUNT, valueOf(10_000))), AggregationScope.ITEM_GROUP,
            smallItemComparison, TaxationMode.CATEGORY_FULL, Disposition.NEXT_RULES, Disposition.NEXT_RULES, List.of());
        AllowanceRule liquor = new AllowanceRule("JP_LIQUOR", 20, ItemSelector.of(ItemCategory.LIQUOR),
            List.of(new AllowanceLimit(AllowanceUnit.BOTTLE, valueOf(3), valueOf(760), null)),
            AggregationScope.SELECTOR, Comparison.LTE, TaxationMode.ITEM_SELECTION, Disposition.TAXABLE,
            Disposition.TAXABLE, List.of(RuleCondition.of(ConditionType.MIN_AGE, 20)));
        AllowanceRule general = new AllowanceRule("JP_GENERAL", 30, ItemSelector.of(ItemCategory.GENERAL),
            List.of(AllowanceLimit.of(AllowanceUnit.AMOUNT, valueOf(200_000))), AggregationScope.SELECTOR,
            Comparison.LTE, TaxationMode.ITEM_SELECTION, Disposition.TAXABLE, Disposition.TAXABLE, List.of());
        List<TaxStep> steps = List.of(
            TaxStep.rate("SIMPLE", 10, ItemSelector.of(ItemCategory.GENERAL), new BigDecimal("0.15")),
            TaxStep.perUnit("LIQUOR_SIMPLE", 10, ItemSelector.of(ItemCategory.LIQUOR), valueOf(200),
                MeasureBasis.VOLUME_ML, valueOf(1000)));
        return new PolicySnapshot("JP", Set.of("JP"), "JPY", "JPY", new RoundingRule(0, RoundingMode.DOWN),
            DeductionOrder.HIGHEST_RATE_FIRST, List.of(small, liquor, general), steps, List.of());
    }

    public static PolicySnapshot jp() {
        return jp(Comparison.LTE);
    }

    static TravelerConditions age(Integer years) {
        return new TravelerConditions(years, years, "KR", "KR", "JP", valueOf(72), valueOf(96), null, null);
    }

    static TravelerConditions adult() {
        return age(30);
    }

    static PolicySnapshot policy(List<TaxStep> steps, AllowanceRule... rules) {
        return new PolicySnapshot("KR", Set.of("KR"), "USD", "KRW", new RoundingRule(0, RoundingMode.DOWN),
            DeductionOrder.HIGHEST_RATE_FIRST, List.of(rules), steps, List.of());
    }

    static PolicySnapshot policy(AllowanceRule... rules) {
        return policy(List.of(), rules);
    }

    static PolicySnapshot kr() {
        return kr(DeductionOrder.HIGHEST_RATE_FIRST, 0);
    }

    static ItemBuilder item(long id, ItemCategory category) {
        return new ItemBuilder(id, category);
    }

    static final class ItemBuilder {

        private final long id;
        private final ItemCategory category;
        private long recipientId = SELF;
        private String subcategory;
        private String groupKey;
        private String taxClass;
        private int quantity = 1;
        private BigDecimal limitValue = BigDecimal.ZERO;
        private BigDecimal taxValue = BigDecimal.ZERO;
        private BigDecimal volumeMl;
        private BigDecimal massGram;
        private BigDecimal pieces;
        private BigDecimal alcohol;

        private ItemBuilder(long id, ItemCategory category) {
            this.id = id;
            this.category = category;
        }

        /**
         * 행 합계 금액. 한도 통화 USD, 세금 통화 KRW (1 USD = 1,400 KRW)
         */
        ItemBuilder usd(String lineTotal) {
            this.limitValue = new BigDecimal(lineTotal);
            this.taxValue = limitValue.multiply(KRW_PER_USD);
            return this;
        }

        /**
         * 행 합계 금액. 한도 통화와 세금 통화가 같은 관할
         */
        ItemBuilder amount(String lineTotal) {
            this.limitValue = new BigDecimal(lineTotal);
            this.taxValue = limitValue;
            return this;
        }

        ItemBuilder quantity(int value) {
            this.quantity = value;
            return this;
        }

        ItemBuilder recipient(long value) {
            this.recipientId = value;
            return this;
        }

        ItemBuilder sub(String value) {
            this.subcategory = value;
            return this;
        }

        ItemBuilder group(String value) {
            this.groupKey = value;
            return this;
        }

        ItemBuilder taxClass(String value) {
            this.taxClass = value;
            return this;
        }

        ItemBuilder volume(long ml) {
            this.volumeMl = valueOf(ml);
            return this;
        }

        ItemBuilder mass(long gram) {
            this.massGram = valueOf(gram);
            return this;
        }

        ItemBuilder pieces(long value) {
            this.pieces = valueOf(value);
            return this;
        }

        ItemBuilder alcohol(String percent) {
            this.alcohol = new BigDecimal(percent);
            return this;
        }

        TaxableItem build() {
            return new TaxableItem(id, recipientId, category, subcategory, groupKey, taxClass, quantity, limitValue,
                taxValue, volumeMl, massGram, pieces, alcohol);
        }
    }
}
