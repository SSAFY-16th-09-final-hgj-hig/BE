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
        @DisplayName("승인됐고 시행 중인 버전을 반환한다")
        void verifiedAndEffective() {
            PolicyVersion version = verified(LocalDate.of(2026, 1, 1), null);

            assertThat(applicable(DAY)).contains(version);
        }

        @Test
        @DisplayName("미검증·추출·검토 중인 버전은 반환하지 않는다")
        void excludesUnapproved() {
            draft(LocalDate.of(2026, 1, 1), null);
            draft(LocalDate.of(2026, 1, 1), null).markExtracted();
            draft(LocalDate.of(2026, 1, 1), null).submitForReview();

            assertThat(applicable(DAY)).isEmpty();
        }

        @Test
        @DisplayName("반려된 버전은 반환하지 않는다")
        void excludesRejected() {
            PolicyVersion version = draft(LocalDate.of(2026, 1, 1), null);
            version.submitForReview();
            version.reject(ADMIN, NOW, "원문 불일치");

            assertThat(applicable(DAY)).isEmpty();
        }

        @Test
        @DisplayName("만료된 버전은 시행 기간 안이어도 반환하지 않는다")
        void excludesExpired() {
            verified(LocalDate.of(2026, 1, 1), null).expire();

            assertThat(applicable(DAY)).isEmpty();
        }

        @Test
        @DisplayName("시행 시작 전이거나 종료 후인 승인 버전은 반환하지 않는다")
        void excludesOutsidePeriod() {
            verified(LocalDate.of(2027, 1, 1), null);
            verified(LocalDate.of(2025, 1, 1), LocalDate.of(2026, 12, 21));

            assertThat(applicable(DAY)).isEmpty();
        }

        @Test
        @DisplayName("시행 종료일 당일까지는 반환한다")
        void includesLastDay() {
            PolicyVersion version = verified(LocalDate.of(2026, 1, 1), DAY);

            assertThat(applicable(DAY)).contains(version);
        }

        @Test
        @DisplayName("기간이 겹치는 승인 버전이 여럿이면 시행 시작일이 가장 늦은 버전을 쓴다")
        void latestEffectiveWins() {
            verified(LocalDate.of(2024, 1, 1), null);
            PolicyVersion newer = verified(LocalDate.of(2026, 4, 1), null);

            assertThat(applicable(DAY)).contains(newer);
            assertThat(applicable(LocalDate.of(2026, 3, 31))).get()
                .extracting(PolicyVersion::getEffectiveFrom).isEqualTo(LocalDate.of(2024, 1, 1));
        }

        @Test
        @DisplayName("시행 시작일까지 같으면 버전 번호가 큰 버전을 쓴다")
        void higherVersionWinsOnTie() {
            verified(LocalDate.of(2026, 1, 1), null);
            PolicyVersion second = verified(LocalDate.of(2026, 1, 1), null);

            assertThat(applicable(DAY)).contains(second);
        }

        @Test
        @DisplayName("다른 관할의 버전은 반환하지 않는다")
        void otherJurisdiction() {
            versionService.createDraft("EU", LocalDate.of(2026, 1, 1), null, DeductionOrder.INPUT_ORDER);
            verified(LocalDate.of(2026, 1, 1), null);

            assertThat(policyReader.findApplicableVersion("EU", DAY)).isEmpty();
        }
    }

    @Nested
    @DisplayName("버전 생성")
    class CreateDraft {

        @Test
        @DisplayName("관할 안에서 버전 번호가 1 부터 차례로 붙는다")
        void sequentialVersionNo() {
            assertThat(draft(LocalDate.of(2026, 1, 1), null).getVersionNo()).isEqualTo(1);
            assertThat(draft(LocalDate.of(2026, 4, 1), null).getVersionNo()).isEqualTo(2);
            assertThat(versionService.createDraft("EU", LocalDate.of(2026, 1, 1), null,
                DeductionOrder.INPUT_ORDER).getVersionNo()).isEqualTo(1);
        }

        @Test
        @DisplayName("없는 관할이면 404 오류")
        void unknownJurisdiction() {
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
        @DisplayName("국가 코드로 속한 관할을 찾는다 (FR, DE -> EU)")
        void countryToJurisdiction() {
            assertThat(policyReader.findJurisdictionByCountry("FR")).contains(eu);
            assertThat(policyReader.findJurisdictionByCountry("DE")).contains(eu);
            assertThat(policyReader.findJurisdictionByCountry("KR")).contains(kr);
        }

        @Test
        @DisplayName("매핑이 없는 국가는 비어 있다")
        void unmappedCountry() {
            assertThat(policyReader.findJurisdictionByCountry("BR")).isEmpty();
        }

        @Test
        @DisplayName("등록된 카테고리는 그 지원 수준, 없으면 미지원")
        void coverage() {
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
