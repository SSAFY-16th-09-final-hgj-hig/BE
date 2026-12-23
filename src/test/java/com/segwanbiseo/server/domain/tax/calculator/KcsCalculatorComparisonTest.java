package com.segwanbiseo.server.domain.tax.calculator;

import static java.math.BigDecimal.valueOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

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
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ConditionType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeclarationScenario;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeductionOrder;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Disposition;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ItemSelector;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.MeasureBasis;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RoundingRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RoundingUnit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RuleCondition;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxAdjustment;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxTier;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxationMode;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.CalculationResult;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ItemAssessment;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleStatus;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ScenarioTax;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * 관세청 여행자 휴대품 예상세액 조회 결과와 엔진 결과 대조 (#48).
 *
 * 기댓값은 관세청 계산기(https://www.customs.go.kr/kcs/ad/tax/ItemTaxCalculation.do)의 계산 함수에
 * 성인 1명, 1 USD = 1,337.88 KRW, 자진신고로 넣어 2026-12-23 에 얻은 값이다.
 * 세율은 같은 날 계산기가 쓰던 값이며, 출처를 붙인 공식 정책은 #24 시드에서 관리한다.
 */
class KcsCalculatorComparisonTest {

    private static final BigDecimal KRW_PER_USD = new BigDecimal("1337.88");

    private final TaxCalculator calculator = TaxCalculator.withDefaults();

    // ---- 정책 ----

    private static BigDecimal rate(String value) {
        return new BigDecimal(value);
    }

    private static ItemSelector taxClass(String... values) {
        return ItemSelector.of(ItemCategory.GENERAL).withTaxClasses(values);
    }

    private static ItemSelector liquor(String... subcategories) {
        return ItemSelector.of(ItemCategory.LIQUOR).withSubcategories(subcategories);
    }

    private static TaxStep luxury(String threshold, String... taxClasses) {
        return TaxStep.tieredPerUnit("SIMPLE", 5, taxClass(taxClasses),
            List.of(new TaxTier(rate(threshold), rate("0.15")), new TaxTier(null, rate("0.45"))));
    }

    private static AllowanceRule rule(String code, int order, ItemSelector selector, TaxationMode mode,
                                      AllowanceLimit... limits) {
        return new AllowanceRule(code, order, selector, List.of(limits), AggregationScope.SELECTOR, Comparison.LTE,
            mode, Disposition.TAXABLE, Disposition.TAXABLE, List.of());
    }

    private static ItemSelector tobacco(String subcategory) {
        return ItemSelector.of(ItemCategory.TOBACCO).withSubcategories(subcategory);
    }

    private static ItemSelector electronics() {
        return taxClass("SMARTPHONE", "COMPUTER", "DIGITAL_CAMERA", "PORTABLE_AUDIO");
    }

    // 종류마다 한도가 따로 있지만 한 종류만 면세한다. 주류·담배는 19세가 되는 해부터
    private static AllowanceRule tobaccoKind(String subcategory, AllowanceLimit limit) {
        return new AllowanceRule("TOBACCO_" + subcategory, 10, tobacco(subcategory), List.of(limit),
            AggregationScope.SELECTOR, Comparison.LTE, TaxationMode.ITEM_SELECTION, Disposition.TAXABLE,
            Disposition.TAXABLE, List.of(RuleCondition.of(ConditionType.MIN_YEAR_AGE, 19)), "TOBACCO");
    }

    private static TaxStep tobaccoTax(String component, String subcategory, int amount, MeasureBasis basis, int per) {
        return TaxStep.perUnit(component, 20, tobacco(subcategory), valueOf(amount), basis, valueOf(per));
    }

    private static PolicySnapshot korea() {
        ItemSelector allLiquor = ItemSelector.of(ItemCategory.LIQUOR);
        ItemSelector tobacco = ItemSelector.of(ItemCategory.TOBACCO);
        List<AllowanceRule> rules = List.of(
            rule("LIQUOR", 10, allLiquor, TaxationMode.ITEM_SELECTION,
                AllowanceLimit.of(AllowanceUnit.LITER, valueOf(2)), AllowanceLimit.of(AllowanceUnit.AMOUNT, valueOf(400))),
            tobaccoKind("CIGARETTE", AllowanceLimit.of(AllowanceUnit.PIECE, valueOf(200))),
            tobaccoKind("HEATED", AllowanceLimit.of(AllowanceUnit.PIECE, valueOf(200))),
            tobaccoKind("CIGAR", AllowanceLimit.of(AllowanceUnit.PIECE, valueOf(50))),
            tobaccoKind("LIQUID", AllowanceLimit.of(AllowanceUnit.MILLILITER, valueOf(20))),
            tobaccoKind("PIPE_TOBACCO", AllowanceLimit.of(AllowanceUnit.GRAM, valueOf(250))),
            rule("PERFUME", 10, ItemSelector.of(ItemCategory.PERFUME), TaxationMode.ITEM_SELECTION,
                AllowanceLimit.of(AllowanceUnit.MILLILITER, valueOf(100))),
            rule("GENERAL", 20, ItemSelector.of(ItemCategory.GENERAL), TaxationMode.EXCESS_ONLY,
                AllowanceLimit.of(AllowanceUnit.AMOUNT, valueOf(800))));
        List<TaxStep> steps = List.of(
            TaxStep.rate("SIMPLE", 5, ItemSelector.of(ItemCategory.GENERAL, ItemCategory.PERFUME), rate("0.15")),
            TaxStep.rate("SIMPLE", 5, taxClass("CLOTHING"), rate("0.18")),
            TaxStep.rate("SIMPLE", 5, taxClass("FUR"), rate("0.19")),
            TaxStep.rate("SIMPLE", 5, electronics(), BigDecimal.ZERO),
            luxury("1923000", "BAG", "WATCH"),
            luxury("4808000", "JEWELRY"),
            TaxStep.rate("CUSTOMS", 10, liquor("WHISKY", "OTHER_SPIRIT"), rate("0.20")),
            TaxStep.rate("CUSTOMS", 10, liquor("WINE", "BRANDY", "SAKE", "GRAIN_WINE"), rate("0.15")),
            TaxStep.rate("CUSTOMS", 10, liquor("BEER", "SOJU"), rate("0.30")),
            TaxStep.rate("CUSTOMS", 10, tobacco, rate("0.40")),
            TaxStep.rate("CUSTOMS", 10, tobacco("LIQUID"), rate("0.08")),
            TaxStep.rate("LIQUOR_TAX", 20, liquor("SPIRIT"), rate("0.72"), TaxStep.BASE, "CUSTOMS"),
            TaxStep.rate("LIQUOR_TAX", 20, liquor("WINE", "SAKE", "GRAIN_WINE"), rate("0.30"), TaxStep.BASE, "CUSTOMS"),
            TaxStep.perUnit("LIQUOR_TAX", 20, liquor("BEER"), rate("885.7"), MeasureBasis.VOLUME_ML, valueOf(1000)),
            TaxStep.rate("EDUCATION_TAX", 30, allLiquor, rate("0.30"), "LIQUOR_TAX"),
            TaxStep.rate("EDUCATION_TAX", 30, liquor("WINE", "SAKE"), rate("0.10"), "LIQUOR_TAX"),
            TaxStep.rate("EDUCATION_TAX", 30, liquor("GRAIN_WINE"), BigDecimal.ZERO, "LIQUOR_TAX"),
            tobaccoTax("EXCISE", "CIGARETTE", 594, MeasureBasis.PIECE, 20),
            tobaccoTax("EXCISE", "HEATED", 529, MeasureBasis.PIECE, 20),
            tobaccoTax("EXCISE", "CIGAR", 61, MeasureBasis.MASS_GRAM, 1),
            tobaccoTax("EXCISE", "LIQUID", 370, MeasureBasis.VOLUME_ML, 1),
            tobaccoTax("EXCISE", "PIPE_TOBACCO", 21, MeasureBasis.MASS_GRAM, 1),
            tobaccoTax("TOBACCO_TAX", "CIGARETTE", 1007, MeasureBasis.PIECE, 20),
            tobaccoTax("TOBACCO_TAX", "HEATED", 897, MeasureBasis.PIECE, 20),
            tobaccoTax("TOBACCO_TAX", "CIGAR", 103, MeasureBasis.MASS_GRAM, 1),
            tobaccoTax("TOBACCO_TAX", "LIQUID", 628, MeasureBasis.VOLUME_ML, 1),
            tobaccoTax("TOBACCO_TAX", "PIPE_TOBACCO", 36, MeasureBasis.MASS_GRAM, 1),
            TaxStep.rate("LOCAL_EDUCATION_TAX", 30, tobacco, rate("0.4399"), "TOBACCO_TAX"),
            TaxStep.rate("VAT", 40, allLiquor, rate("0.10"), TaxStep.BASE, "CUSTOMS", "LIQUOR_TAX", "EDUCATION_TAX"),
            TaxStep.rate("VAT", 40, tobacco, rate("0.10"), TaxStep.BASE, "CUSTOMS", "EXCISE"),
            TaxStep.rate("VAT", 40, electronics(), rate("0.10")));
        List<TaxAdjustment> adjustments = List.of(
            new TaxAdjustment("SELF_REPORT", 10, Set.of(DeclarationScenario.SELF_REPORTED), AdjustmentType.REDUCTION,
                List.of("SIMPLE", "CUSTOMS"), rate("0.30"), valueOf(200_000), null)
                .withStage(AdjustmentStage.BEFORE_NEXT_TAXES),
            new TaxAdjustment("PENALTY", 20, Set.of(DeclarationScenario.UNDECLARED), AdjustmentType.SURCHARGE,
                List.of(TaxAdjustment.TOTAL), rate("0.40"), null, null),
            new TaxAdjustment("REPEATED_PENALTY", 20, Set.of(DeclarationScenario.REPEATED_UNDECLARED),
                AdjustmentType.SURCHARGE, List.of(TaxAdjustment.TOTAL), rate("0.60"), null, null),
            new TaxAdjustment("MINIMUM", 30, Set.of(DeclarationScenario.values()), AdjustmentType.WAIVE_BELOW,
                List.of(TaxAdjustment.TOTAL), null, null, valueOf(10_000)));
        return new PolicySnapshot("KR", Set.of("KR"), "USD", "KRW",
            new RoundingRule(-1, RoundingMode.DOWN, RoundingUnit.COMPONENT), DeductionOrder.DOMESTIC_THEN_HIGHEST_RATE, rules,
            steps, adjustments);
    }

    // ---- 품목 (가격은 물품 1개 기준) ----

    private record Goods(ItemCategory category, String subcategory, String taxClass, String usd, int quantity,
                         Integer volumeMl, Integer massGram, Integer pieces, boolean arrivalDomestic) {

        TaxableItem toItem(long id) {
            BigDecimal limit = new BigDecimal(usd).multiply(valueOf(quantity));
            return new TaxableItem(id, Fixtures.SELF, category, subcategory, null, taxClass, quantity, limit,
                limit.multiply(KRW_PER_USD), decimal(volumeMl), decimal(massGram),
                decimal(pieces), null, arrivalDomestic);
        }
    }

    private static BigDecimal decimal(Integer value) {
        return value == null ? null : valueOf(value);
    }

    private static Goods goods(String taxClass, String usd, int quantity) {
        return new Goods(ItemCategory.GENERAL, null, taxClass, usd, quantity, null, null, null, false);
    }

    private static Goods goods(String taxClass, String usd) {
        return goods(taxClass, usd, 1);
    }

    private static Goods bottle(String subcategory, int ml, String usd, int quantity) {
        return new Goods(ItemCategory.LIQUOR, subcategory, null, usd, quantity, ml, null, null, false);
    }

    private static Goods perfume(int ml, String usd, int quantity) {
        return new Goods(ItemCategory.PERFUME, null, null, usd, quantity, ml, null, null, false);
    }

    private static Goods carton(String usd, int quantity) {
        return new Goods(ItemCategory.TOBACCO, "CIGARETTE", null, usd, quantity, null, null, 200, false);
    }

    private static Goods tobacco(String subcategory, String usd, Integer ml, Integer gram, Integer pieces) {
        return new Goods(ItemCategory.TOBACCO, subcategory, null, usd, 1, ml, gram, pieces, false);
    }

    private static Goods arrivalDomestic(String taxClass, String usd) {
        return new Goods(ItemCategory.GENERAL, null, taxClass, usd, 1, null, null, null, true);
    }

    private CalculationResult calculate(List<Goods> goods) {
        List<TaxableItem> items = Stream.iterate(0, i -> i < goods.size(), i -> i + 1)
            .map(i -> goods.get(i).toItem(i + 1)).toList();
        return calculator.calculate(new CalculationRequest(korea(), Fixtures.adult(), items, Fixtures.SELF));
    }

    private static ScenarioTax scenario(CalculationResult result, DeclarationScenario scenario) {
        return result.scenarios().stream().filter(tax -> tax.scenario() == scenario).findFirst().orElseThrow();
    }

    // ---- 대조 ----

    static Stream<Arguments> 관세청_조회_결과() {
        return Stream.of(
            // 일반 품목: 기본 한도 경계와 간이세율
            Arguments.of("일반 800", 0, List.of(goods("GENERAL", "800"))),
            Arguments.of("일반 801", 140, List.of(goods("GENERAL", "801"))),
            Arguments.of("일반 849", 6_880, List.of(goods("GENERAL", "849"))),
            Arguments.of("일반 850", 7_020, List.of(goods("GENERAL", "850"))),
            Arguments.of("일반 870", 9_830, List.of(goods("GENERAL", "870"))),
            Arguments.of("일반 872", 10_110, List.of(goods("GENERAL", "872"))),
            Arguments.of("일반 1000", 28_090, List.of(goods("GENERAL", "1000"))),
            Arguments.of("의류 1000", 33_710, List.of(goods("CLOTHING", "1000"))),
            Arguments.of("의류 333.33 x 3", 33_710, List.of(goods("CLOTHING", "333.33", 3))),
            Arguments.of("모피 1000", 35_590, List.of(goods("FUR", "1000"))),
            Arguments.of("스마트폰 1000", 26_750, List.of(goods("SMARTPHONE", "1000"))),
            Arguments.of("스마트폰 1000 + 일반 500", 93_650,
                List.of(goods("SMARTPHONE", "1000"), goods("GENERAL", "500"))),
            Arguments.of("의류 300 + 모피 600 + 일반 500", 87_080,
                List.of(goods("CLOTHING", "300"), goods("FUR", "600"), goods("GENERAL", "500"))),
            // 감면 상한 20만 원
            Arguments.of("일반 4300", 502_380, List.of(goods("GENERAL", "4300"))),
            Arguments.of("일반 7000", 1_044_220, List.of(goods("GENERAL", "7000"))),
            // 고가품: 물품마다 기준 금액, 45% 구간부터 공제
            Arguments.of("가방 3000", 547_600, List.of(goods("BAG", "3000"))),
            Arguments.of("가방 1500 x 2", 309_040, List.of(goods("BAG", "1500", 2))),
            Arguments.of("가방 1500 두 행", 309_040, List.of(goods("BAG", "1500"), goods("BAG", "1500"))),
            Arguments.of("가방 3000 x 2", 1_776_830, List.of(goods("BAG", "3000", 2))),
            Arguments.of("시계 2000 + 가방 1700", 414_480, List.of(goods("WATCH", "2000"), goods("BAG", "1700"))),
            Arguments.of("가방 1500 + 의류 1000", 246_180, List.of(goods("BAG", "1500"), goods("CLOTHING", "1000"))),
            Arguments.of("귀금속 6000", 1_488_230, List.of(goods("JEWELRY", "6000"))),
            // 주류: 별도 한도, 관세 감면 후 누적 과세
            Arguments.of("위스키 700ml 400", 0, List.of(bottle("WHISKY", 700, "400", 1))),
            Arguments.of("위스키 700ml 500", 955_050, List.of(bottle("WHISKY", 700, "500", 1))),
            Arguments.of("위스키 700ml 100 x 3", 191_000, List.of(bottle("WHISKY", 700, "100", 3))),
            Arguments.of("위스키 600ml 100 x 3", 0, List.of(bottle("WHISKY", 600, "100", 3))),
            Arguments.of("위스키 500ml 90 x 5", 171_880, List.of(bottle("WHISKY", 500, "90", 5))),
            Arguments.of("브랜디 700ml 450", 814_670, List.of(bottle("BRANDY", 700, "450", 1))),
            Arguments.of("와인 750ml 300 x 2", 247_470, List.of(bottle("WINE", 750, "300", 2))),
            Arguments.of("맥주 500ml 3 x 6 (종량세)", 3_900, List.of(bottle("BEER", 500, "3", 6))),
            // 향수
            Arguments.of("향수 100ml", 0, List.of(perfume(100, "100", 1))),
            Arguments.of("향수 101ml", 14_050, List.of(perfume(101, "100", 1))),
            Arguments.of("향수 60ml x 2", 14_050, List.of(perfume(60, "100", 2))),
            // 담배 (10갑 = 1보루)
            Arguments.of("담배 1보루", 0, List.of(carton("50", 1))),
            Arguments.of("담배 2보루", 48_310, List.of(carton("50", 2))),
            // 담배는 한 종류만 면세 (세금이 큰 종류를 면세)
            Arguments.of("궐련 1보루 + 가열식 1보루", 46_020,
                List.of(carton("50", 1), tobacco("HEATED", "50", null, null, 200))),
            Arguments.of("궐련 2보루 + 가열식 1보루", 94_330,
                List.of(carton("50", 2), tobacco("HEATED", "50", null, null, 200))),
            Arguments.of("액상 20ml", 0, List.of(tobacco("LIQUID", "20", 20, null, null))),
            Arguments.of("액상 20ml + 궐련 1보루", 30_530,
                List.of(tobacco("LIQUID", "20", 20, null, null), carton("50", 1))),
            Arguments.of("시가 50개비(50g) + 궐련 1보루", 43_500,
                List.of(tobacco("CIGAR", "60", null, 50, 50), carton("50", 1))),
            Arguments.of("파이프 250g + 궐련 1보루", 48_310,
                List.of(tobacco("PIPE_TOBACCO", "60", null, 250, null), carton("50", 1))),
            // 세분화한 주류·전자기기
            Arguments.of("소주 1L 500", 1_054_770, List.of(bottle("SOJU", 1000, "500", 1))),
            Arguments.of("보드카 1L 500", 955_050, List.of(bottle("OTHER_SPIRIT", 1000, "500", 1))),
            Arguments.of("사케 1.8L 500", 412_450, List.of(bottle("SAKE", 1800, "500", 1))),
            Arguments.of("약주 1.8L 500", 388_070, List.of(bottle("GRAIN_WINE", 1800, "500", 1))),
            Arguments.of("노트북 1500", 93_650, List.of(goods("COMPUTER", "1500"))),
            Arguments.of("디지털카메라 1500", 93_650, List.of(goods("DIGITAL_CAMERA", "1500"))),
            Arguments.of("MP3 1000", 26_750, List.of(goods("PORTABLE_AUDIO", "1000"))),
            // 감면 상한을 여러 물품이 나눠 쓰는 경우 (감면 효과가 큰 주류부터)
            Arguments.of("위스키 1000 + 가방 3000", 2_537_990,
                List.of(bottle("WHISKY", 700, "1000", 1), goods("BAG", "3000"))),
            Arguments.of("가방 3000 + 위스키 1000 (입력 순서 반대)", 2_537_990,
                List.of(goods("BAG", "3000"), bottle("WHISKY", 700, "1000", 1))),
            Arguments.of("위스키 1000 + 와인 500 + 일반 5000", 3_075_800,
                List.of(bottle("WHISKY", 700, "1000", 1), bottle("WINE", 750, "500", 1), goods("GENERAL", "5000"))),
            // 세율이 같을 때의 공제·감면 배정 순서 (비싼 물품, 상한 이내 감면액이 큰 물품부터)
            Arguments.of("시계 1681 x 2 + 일반 1559 x 2 + 스마트폰 2827 x 3", 2_074_490,
                List.of(goods("WATCH", "1681", 2), goods("GENERAL", "1559", 2), goods("SMARTPHONE", "2827", 3))),
            Arguments.of("의류 293 x 3 + 향수 + 의류 3289 x 2 + 시계 236 x 2", 1_543_560,
                List.of(goods("CLOTHING", "293", 3), perfume(100, "228", 2), goods("CLOTHING", "3289", 2),
                    goods("WATCH", "236", 2))),
            Arguments.of("가방 3468 x 3 + 가방 2454 x 3 + 스마트폰 140 x 3 + 브랜디 260 x 3", 7_581_770,
                List.of(goods("BAG", "3468", 3), goods("BAG", "2454", 3), goods("SMARTPHONE", "140", 3),
                    bottle("BRANDY", 700, "260", 3))),
            Arguments.of("모든 종류", 1_162_560,
                List.of(bottle("WHISKY", 700, "500", 1), perfume(101, "100", 1), carton("50", 2),
                    goods("BAG", "1500"), goods("CLOTHING", "333.33"))));
    }

    @ParameterizedTest(name = "{0} -> {1}원")
    @MethodSource("관세청_조회_결과")
    void 자진신고_예상_세액이_관세청_계산기와_같다(String name, int expected, List<Goods> goods) {
        CalculationResult result = calculate(goods);

        assertThat(scenario(result, DeclarationScenario.SELF_REPORTED).estimatedTotal())
            .isEqualByComparingTo(valueOf(expected));
        assertThat(result.indeterminate()).isFalse();
    }

    @Test
    void 관세를_먼저_감면하고_줄어든_관세로_다음_세금을_계산한다() {
        ScenarioTax tax = scenario(calculate(List.of(bottle("WHISKY", 700, "500", 1))),
            DeclarationScenario.SELF_REPORTED);

        assertThat(tax.adjustedComponents()).usingComparatorForType(BigDecimal::compareTo, BigDecimal.class)
            .containsEntry("CUSTOMS", new BigDecimal("93650.000000"))
            .containsEntry("LIQUOR_TAX", new BigDecimal("549060.000000"))
            .containsEntry("EDUCATION_TAX", new BigDecimal("164710.000000"))
            .containsEntry("VAT", new BigDecimal("147630.000000"));
        assertThat(tax.adjustments().getFirst().amount()).isEqualByComparingTo("-40134");
    }

    // 감면 전 세액은 14,040원이지만 감면 후 9,830원이라 걷지 않는다
    @Test
    void 감면_후_세액이_만원_미만이면_예상_세액은_남기고_납부액은_0원이다() {
        CalculationResult result = calculate(List.of(goods("GENERAL", "870")));
        ScenarioTax tax = scenario(result, DeclarationScenario.SELF_REPORTED);

        assertThat(tax.estimatedTotal()).isEqualByComparingTo("9830");
        assertThat(tax.total()).isEqualByComparingTo("0");
        assertThat(tax.waived()).isTrue();
        assertThat(result.splits().getFirst().shares()).allSatisfy(share ->
            assertThat(share.taxShare()).isEqualByComparingTo("0"));
    }

    @Test
    void 만원_이상이면_예상_세액을_그대로_납부한다() {
        ScenarioTax tax = scenario(calculate(List.of(goods("GENERAL", "872"))), DeclarationScenario.SELF_REPORTED);

        assertThat(tax.total()).isEqualByComparingTo("10110");
        assertThat(tax.waived()).isFalse();
    }

    // 감면 없는 간이세액 40,130원의 40% = 16,052원 -> 합계 56,182원을 10원 단위로 버림
    @Test
    void 미신고면_감면_없이_가산세를_더한다() {
        ScenarioTax tax = scenario(calculate(List.of(goods("GENERAL", "1000"))), DeclarationScenario.UNDECLARED);

        assertThat(tax.estimatedTotal()).isEqualByComparingTo("56180");
        assertThat(tax.adjustedComponents()).isEqualTo(tax.componentTotals());
    }

    // 감면 없는 간이세액 40,130원의 60% = 24,078원 -> 합계 64,208원을 10원 단위로 버림
    @Test
    void 반복_미신고면_가산세_60퍼센트를_더한다() {
        ScenarioTax tax = scenario(calculate(List.of(goods("GENERAL", "1000"))),
            DeclarationScenario.REPEATED_UNDECLARED);

        assertThat(tax.estimatedTotal()).isEqualByComparingTo("64200");
    }

    // 입국장 내국물품 500 을 먼저 공제하면 남은 한도는 300 -> 모피 1,000 중 700 과세 (관세청 계산기는 내국물품을 구분하지 않는다)
    @Test
    void 입국장에서_산_내국물품을_세율이_높은_물품보다_먼저_공제한다() {
        CalculationResult result = calculate(List.of(goods("FUR", "1000"), arrivalDomestic("GENERAL", "500")));

        assertThat(result.items()).extracting(ItemAssessment::itemId, item -> item.taxableLimitValue().intValue())
            .containsExactlyInAnyOrder(tuple(1L, 700), tuple(2L, 0));
        assertThat(result.deductionOrder()).containsExactly(2L, 1L);
    }

    @Test
    void 고르지_않은_담배_종류는_이유를_남긴다() {
        CalculationResult result = calculate(
            List.of(carton("50", 1), tobacco("HEATED", "50", null, null, 200)));

        assertThat(status(result, "TOBACCO_CIGARETTE")).isEqualTo(RuleStatus.WITHIN);
        assertThat(status(result, "TOBACCO_HEATED")).isEqualTo(RuleStatus.NOT_SELECTED);
        assertThat(status(result, "TOBACCO_LIQUID")).isEqualTo(RuleStatus.NO_ITEMS);
    }

    private static RuleStatus status(CalculationResult result, String code) {
        return result.ruleEvaluations().stream().filter(rule -> rule.ruleCode().equals(code)).findFirst().orElseThrow()
            .status();
    }
}
