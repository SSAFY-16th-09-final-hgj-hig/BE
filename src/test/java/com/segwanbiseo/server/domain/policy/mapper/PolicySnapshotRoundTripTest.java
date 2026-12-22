package com.segwanbiseo.server.domain.policy.mapper;

import static java.math.BigDecimal.valueOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.policy.PolicySources;
import com.segwanbiseo.server.domain.policy.entity.CustomsJurisdiction;
import com.segwanbiseo.server.domain.policy.entity.JurisdictionCountry;
import com.segwanbiseo.server.domain.policy.entity.PolicyVersion;
import com.segwanbiseo.server.domain.policy.exception.PolicyErrorCode;
import com.segwanbiseo.server.domain.policy.repository.CustomsJurisdictionRepository;
import com.segwanbiseo.server.domain.policy.repository.JurisdictionCountryRepository;
import com.segwanbiseo.server.domain.policy.service.PolicyReader;
import com.segwanbiseo.server.domain.policy.service.PolicyVersionService;
import com.segwanbiseo.server.domain.tax.calculator.Fixtures;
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
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RoundingRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RuleCondition;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxAdjustment;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxTier;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxationMode;
import com.segwanbiseo.server.global.exception.GeneralException;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * 엔진 입력 -> DB 저장 -> 승인 -> 다시 읽은 엔진 입력이 원래와 같은지 (값·단위·순서 손실 없음)
 */
@ActiveProfiles("test")
@SpringBootTest
@Transactional
class PolicySnapshotRoundTripTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 22);

    @Autowired
    private PolicyVersionService versionService;

    @Autowired
    private PolicyReader policyReader;

    @Autowired
    private CustomsJurisdictionRepository jurisdictionRepository;

    @Autowired
    private JurisdictionCountryRepository countryRepository;

    @Autowired
    private EntityManager em;

    /**
     * 스냅샷의 관할 단위 값으로 관할·국가를 만들고, 규칙을 저장해 승인한 뒤 DB 에서 다시 읽는다
     */
    private PolicySnapshot roundTrip(PolicySnapshot source) {
        CustomsJurisdiction jurisdiction = jurisdictionRepository.save(CustomsJurisdiction.builder()
            .code(source.jurisdictionCode())
            .name(source.jurisdictionCode())
            .limitCurrency(source.limitCurrency())
            .taxCurrency(source.taxCurrency())
            .roundingScale(source.rounding().scale())
            .roundingMode(source.rounding().mode())
            .build());
        source.memberCountries().forEach(country -> countryRepository.save(
            JurisdictionCountry.builder().jurisdiction(jurisdiction).countryCode(country).build()));

        PolicyVersion version = versionService.createDraft(source.jurisdictionCode(), LocalDate.of(2026, 1, 1),
            null, source.deductionOrder());
        versionService.addRules(version, source);
        PolicySources.addOfficial(version);
        version.submitForReview();
        version.approve(1L, LocalDateTime.of(2026, 12, 22, 10, 0));

        em.flush();
        em.clear();
        return policyReader.findApplicableSnapshot(source.jurisdictionCode(), DAY).orElseThrow();
    }

    private static void assertSameSnapshot(PolicySnapshot actual, PolicySnapshot expected) {
        assertThat(actual)
            .usingRecursiveComparison()
            .withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
            .isEqualTo(expected);
    }

    @Test
    @DisplayName("한국 정책: 주류 2L·USD 400, 담배 환산 단위, 기본 USD 800, 누적 세금 단계, 신고 조정이 그대로 복원된다")
    void korea() {
        PolicySnapshot source = Fixtures.krFull();

        assertSameSnapshot(roundTrip(source), source);
    }

    @Test
    @DisplayName("일본 정책: 엔화 한도, 소액 면세(같은 품목 그룹), 병 단위(760ml), 리터당 정액세가 그대로 복원된다")
    void japan() {
        PolicySnapshot source = Fixtures.jp();

        assertSameSnapshot(roundTrip(source), source);
    }

    @Test
    @DisplayName("여러 국가 관할, 목록·소수 조건, 도수 선택자, 구간 세율(끝 구간 무제한), 최저한 면제도 복원된다")
    void edgeValues() {
        AllowanceRule liquor = new AllowanceRule("EU_SPIRITS", 10,
            new ItemSelector(Set.of(ItemCategory.LIQUOR), Set.of("SPIRIT", "LIQUEUR"), Set.of(), new BigDecimal("22")),
            List.of(new AllowanceLimit(AllowanceUnit.OUNCE, valueOf(34), new BigDecimal("29.5735"), null),
                AllowanceLimit.of(AllowanceUnit.LITER, BigDecimal.ONE)),
            AggregationScope.SELECTOR, Comparison.LT, TaxationMode.CATEGORY_FULL, Disposition.NEXT_RULES,
            Disposition.NEXT_RULES,
            List.of(RuleCondition.of(ConditionType.TRANSPORT_MODE_IN, Set.of("AIR", "SEA")),
                RuleCondition.of(ConditionType.NON_RESIDENT),
                new RuleCondition(ConditionType.MIN_STAY_HOURS, new BigDecimal("24.5"), null),
                RuleCondition.of(ConditionType.DEPARTURE_COUNTRY_NOT_IN, Set.of("CH", "NO"))));
        AllowanceRule general = new AllowanceRule("EU_GENERAL", 20, ItemSelector.all(),
            List.of(AllowanceLimit.of(AllowanceUnit.AMOUNT, valueOf(430))), AggregationScope.ALL, Comparison.LTE,
            TaxationMode.EXCESS_ONLY, Disposition.TAXABLE, Disposition.TAXABLE, List.of());
        TaxStep tiered = TaxStep.tiered("FLAT", 10, ItemSelector.all(),
            List.of(new TaxTier(valueOf(1000), new BigDecimal("0.025")), new TaxTier(null, new BigDecimal("0.1"))));
        TaxAdjustment waive = new TaxAdjustment("DE_MINIMIS", 10,
            Set.of(DeclarationScenario.SELF_REPORTED, DeclarationScenario.UNDECLARED), AdjustmentType.WAIVE_BELOW,
            List.of(TaxAdjustment.TOTAL), null, null, new BigDecimal("1.50"));
        PolicySnapshot source = new PolicySnapshot("EU", Set.of("FR", "DE", "IT"), "EUR", "EUR",
            new RoundingRule(2, RoundingMode.HALF_UP), DeductionOrder.INPUT_ORDER, List.of(liquor, general),
            List.of(tiered), List.of(waive));

        assertSameSnapshot(roundTrip(source), source);
    }

    @Test
    @DisplayName("관할 단위 값(통화·절사·공제 순서·소속 국가)이 버전과 다르면 저장하지 않는다")
    void rejectsMismatchedSnapshot() {
        PolicySnapshot korea = Fixtures.krFull();
        CustomsJurisdiction kr = jurisdictionRepository.save(CustomsJurisdiction.builder()
            .code("KR").name("대한민국").limitCurrency("USD").taxCurrency("KRW")
            .roundingScale(-1).roundingMode(RoundingMode.DOWN)
            .build());
        countryRepository.save(JurisdictionCountry.builder().jurisdiction(kr).countryCode("KR").build());
        PolicyVersion version = versionService.createDraft("KR", LocalDate.of(2026, 1, 1), null,
            DeductionOrder.HIGHEST_RATE_FIRST);

        assertThatThrownBy(() -> versionService.addRules(version, korea))
            .isInstanceOf(GeneralException.class)
            .extracting(e -> ((GeneralException) e).getErrorCode())
            .isEqualTo(PolicyErrorCode.SNAPSHOT_MISMATCH);
        assertThat(version.getAllowanceRules()).isEmpty();
    }

    @Test
    @DisplayName("승인된 버전에는 규칙을 추가할 수 없다 (새 버전을 만든다)")
    void approvedVersionIsLocked() {
        PolicySnapshot korea = Fixtures.krFull();
        roundTrip(korea);
        PolicyVersion approved = policyReader.findApplicableVersion("KR", DAY).orElseThrow();

        assertThatThrownBy(() -> versionService.addRules(approved, korea))
            .isInstanceOf(GeneralException.class)
            .extracting(e -> ((GeneralException) e).getErrorCode())
            .isEqualTo(PolicyErrorCode.POLICY_NOT_EDITABLE);
    }

    @Test
    @DisplayName("승인 전 버전은 계산용 조회에 나오지 않는다")
    void draftNotServed() {
        CustomsJurisdiction jp = jurisdictionRepository.save(CustomsJurisdiction.builder()
            .code("JP").name("일본").limitCurrency("JPY").taxCurrency("JPY")
            .roundingScale(0).roundingMode(RoundingMode.DOWN)
            .build());
        countryRepository.save(JurisdictionCountry.builder().jurisdiction(jp).countryCode("JP").build());
        PolicyVersion draft = versionService.createDraft("JP", LocalDate.of(2026, 1, 1), null,
            DeductionOrder.HIGHEST_RATE_FIRST);
        versionService.addRules(draft, Fixtures.jp());
        draft.submitForReview();

        assertThat(policyReader.findApplicableSnapshot("JP", DAY)).isEmpty();
    }
}
