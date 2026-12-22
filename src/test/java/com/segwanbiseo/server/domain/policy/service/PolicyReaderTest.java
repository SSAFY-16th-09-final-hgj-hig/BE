package com.segwanbiseo.server.domain.policy.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.policy.PolicySources;
import com.segwanbiseo.server.domain.policy.entity.CoverageLevel;
import com.segwanbiseo.server.domain.policy.entity.CustomsJurisdiction;
import com.segwanbiseo.server.domain.policy.entity.JurisdictionCountry;
import com.segwanbiseo.server.domain.policy.entity.JurisdictionCoverage;
import com.segwanbiseo.server.domain.policy.entity.PolicyVersion;
import com.segwanbiseo.server.domain.policy.exception.PolicyErrorCode;
import com.segwanbiseo.server.domain.policy.repository.CustomsJurisdictionRepository;
import com.segwanbiseo.server.domain.policy.repository.JurisdictionCountryRepository;
import com.segwanbiseo.server.domain.policy.repository.JurisdictionCoverageRepository;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeductionOrder;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@ActiveProfiles("test")
@SpringBootTest
@Transactional
class PolicyReaderTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 22);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 22, 10, 0);
    private static final Long ADMIN = 1L;

    @Autowired
    private PolicyReader policyReader;

    @Autowired
    private PolicyVersionService versionService;

    @Autowired
    private CustomsJurisdictionRepository jurisdictionRepository;

    @Autowired
    private JurisdictionCountryRepository countryRepository;

    @Autowired
    private JurisdictionCoverageRepository coverageRepository;

    private CustomsJurisdiction kr;
    private CustomsJurisdiction eu;

    @BeforeEach
    void setUp() {
        kr = jurisdictionRepository.save(jurisdiction("KR", "대한민국", "USD", "KRW"));
        eu = jurisdictionRepository.save(jurisdiction("EU", "유럽연합", "EUR", "EUR"));
        countryRepository.save(JurisdictionCountry.builder().jurisdiction(kr).countryCode("KR").build());
        countryRepository.save(JurisdictionCountry.builder().jurisdiction(eu).countryCode("FR").build());
        countryRepository.save(JurisdictionCountry.builder().jurisdiction(eu).countryCode("DE").build());
    }

    private static CustomsJurisdiction jurisdiction(String code, String name, String limit, String tax) {
        return CustomsJurisdiction.builder()
            .code(code).name(name).limitCurrency(limit).taxCurrency(tax)
            .roundingScale(0).roundingMode(RoundingMode.DOWN)
            .build();
    }

    private PolicyVersion draft(LocalDate from, LocalDate to) {
        return versionService.createDraft("KR", from, to, DeductionOrder.HIGHEST_RATE_FIRST);
    }

    private PolicyVersion verified(LocalDate from, LocalDate to) {
        PolicyVersion version = draft(from, to);
        PolicySources.addOfficial(version);
        version.submitForReview();
        version.approve(ADMIN, NOW);
        return version;
    }

    private Optional<PolicyVersion> applicable(LocalDate date) {
        return policyReader.findApplicableVersion("KR", date);
    }

    @Nested
    @DisplayName("계산에 쓸 정책 버전 조회")
    class ApplicableVersion {

        @Test
        void 승인됐고_시행_중인_버전을_반환한다() {
            PolicyVersion version = verified(LocalDate.of(2026, 1, 1), null);

            assertThat(applicable(DAY)).contains(version);
        }

        @Test
        void 미검증_추출_검토_중인_버전은_반환하지_않는다() {
            draft(LocalDate.of(2026, 1, 1), null);
            draft(LocalDate.of(2026, 1, 1), null).markExtracted();
            draft(LocalDate.of(2026, 1, 1), null).submitForReview();

            assertThat(applicable(DAY)).isEmpty();
        }

        @Test
        void 반려된_버전은_반환하지_않는다() {
            PolicyVersion version = draft(LocalDate.of(2026, 1, 1), null);
            version.submitForReview();
            version.reject(ADMIN, NOW, "원문 불일치");

            assertThat(applicable(DAY)).isEmpty();
        }

        @Test
        void 만료된_버전은_시행_기간_안이어도_반환하지_않는다() {
            verified(LocalDate.of(2026, 1, 1), null).expire();

            assertThat(applicable(DAY)).isEmpty();
        }

        @Test
        void 시행_시작_전이거나_종료_후인_승인_버전은_반환하지_않는다() {
            verified(LocalDate.of(2027, 1, 1), null);
            verified(LocalDate.of(2025, 1, 1), LocalDate.of(2026, 12, 21));

            assertThat(applicable(DAY)).isEmpty();
        }

        @Test
        void 시행_종료일_당일까지는_반환한다() {
            PolicyVersion version = verified(LocalDate.of(2026, 1, 1), DAY);

            assertThat(applicable(DAY)).contains(version);
        }

        @Test
        void 기간이_겹치는_승인_버전이_여럿이면_시행_시작일이_가장_늦은_버전을_쓴다() {
            verified(LocalDate.of(2024, 1, 1), null);
            PolicyVersion newer = verified(LocalDate.of(2026, 4, 1), null);

            assertThat(applicable(DAY)).contains(newer);
            assertThat(applicable(LocalDate.of(2026, 3, 31))).get()
                .extracting(PolicyVersion::getEffectiveFrom).isEqualTo(LocalDate.of(2024, 1, 1));
        }

        @Test
        void 시행_시작일까지_같으면_버전_번호가_큰_버전을_쓴다() {
            verified(LocalDate.of(2026, 1, 1), null);
            PolicyVersion second = verified(LocalDate.of(2026, 1, 1), null);

            assertThat(applicable(DAY)).contains(second);
        }

        @Test
        void 다른_관할의_버전은_반환하지_않는다() {
            versionService.createDraft("EU", LocalDate.of(2026, 1, 1), null, DeductionOrder.INPUT_ORDER);
            verified(LocalDate.of(2026, 1, 1), null);

            assertThat(policyReader.findApplicableVersion("EU", DAY)).isEmpty();
        }
    }

    @Nested
    @DisplayName("버전 생성")
    class CreateDraft {

        @Test
        void 관할_안에서_버전_번호가_1부터_차례로_붙는다() {
            assertThat(draft(LocalDate.of(2026, 1, 1), null).getVersionNo()).isEqualTo(1);
            assertThat(draft(LocalDate.of(2026, 4, 1), null).getVersionNo()).isEqualTo(2);
            assertThat(versionService.createDraft("EU", LocalDate.of(2026, 1, 1), null,
                DeductionOrder.INPUT_ORDER).getVersionNo()).isEqualTo(1);
        }

        @Test
        void 없는_관할이면_404_오류가_발생한다() {
            assertThatThrownBy(() -> versionService.createDraft("XX", DAY, null, DeductionOrder.INPUT_ORDER))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getErrorCode())
                .isEqualTo(PolicyErrorCode.JURISDICTION_NOT_FOUND);
        }
    }

    @Nested
    @DisplayName("국가·지원 수준")
    class CountryAndCoverage {

        @Test
        void 국가_코드로_속한_관할을_찾는다() {
            assertThat(policyReader.findJurisdictionByCountry("FR")).contains(eu);
            assertThat(policyReader.findJurisdictionByCountry("DE")).contains(eu);
            assertThat(policyReader.findJurisdictionByCountry("KR")).contains(kr);
        }

        @Test
        void 매핑이_없는_국가는_비어_있다() {
            assertThat(policyReader.findJurisdictionByCountry("BR")).isEmpty();
        }

        @Test
        void 등록된_카테고리는_그_지원_수준이고_없으면_미지원이다() {
            coverageRepository.save(JurisdictionCoverage.builder()
                .jurisdiction(kr).category(ItemCategory.LIQUOR).level(CoverageLevel.TAX_CALCULATION).build());
            coverageRepository.save(JurisdictionCoverage.builder()
                .jurisdiction(eu).category(ItemCategory.LIQUOR).level(CoverageLevel.GUIDE_ONLY).build());

            assertThat(policyReader.coverageOf(kr, ItemCategory.LIQUOR)).isEqualTo(CoverageLevel.TAX_CALCULATION);
            assertThat(policyReader.coverageOf(eu, ItemCategory.LIQUOR)).isEqualTo(CoverageLevel.GUIDE_ONLY);
            assertThat(policyReader.coverageOf(kr, ItemCategory.TOBACCO)).isEqualTo(CoverageLevel.UNSUPPORTED);
        }
    }
}
