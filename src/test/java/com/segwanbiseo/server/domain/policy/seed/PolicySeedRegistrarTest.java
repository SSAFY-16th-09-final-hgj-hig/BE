package com.segwanbiseo.server.domain.policy.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.policy.entity.CoverageLevel;
import com.segwanbiseo.server.domain.policy.entity.CustomsJurisdiction;
import com.segwanbiseo.server.domain.policy.entity.JurisdictionCoverage;
import com.segwanbiseo.server.domain.policy.entity.PolicyVersion;
import com.segwanbiseo.server.domain.policy.entity.VerificationStatus;
import com.segwanbiseo.server.domain.policy.exception.PolicyErrorCode;
import com.segwanbiseo.server.domain.policy.repository.CustomsJurisdictionRepository;
import com.segwanbiseo.server.domain.policy.repository.JurisdictionCoverageRepository;
import com.segwanbiseo.server.domain.policy.repository.PolicyVersionRepository;
import com.segwanbiseo.server.domain.policy.service.PolicyReader;
import com.segwanbiseo.server.global.exception.GeneralException;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * 정책 파일 -> DB 등록 -> 계산용 조회 (#24)
 */
@ActiveProfiles("test")
@SpringBootTest
@Transactional
class PolicySeedRegistrarTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 23);

    @Autowired
    private PolicySeedReader reader;

    @Autowired
    private PolicySeedRegistrar registrar;

    @Autowired
    private PolicyReader policyReader;

    @Autowired
    private PolicyVersionRepository versionRepository;

    @Autowired
    private CustomsJurisdictionRepository jurisdictionRepository;

    @Autowired
    private JurisdictionCoverageRepository coverageRepository;

    @Autowired
    private EntityManager em;

    private PolicySeed korea() {
        return reader.readAll().stream().filter(seed -> seed.key().equals("KR-2026-04")).findFirst().orElseThrow();
    }

    private void saveKorea(int roundingScale) {
        jurisdictionRepository.save(CustomsJurisdiction.builder()
            .code("KR").name("대한민국").limitCurrency("USD").taxCurrency("KRW")
            .roundingScale(roundingScale).roundingMode(RoundingMode.DOWN)
            .roundingUnit(korea().jurisdiction().rounding().unit())
            .build());
    }

    @Test
    void 등록한_정책을_다시_읽으면_파일과_같다() {
        assertThat(registrar.register(korea())).isTrue();
        em.flush();
        em.clear();

        assertThat(policyReader.findApplicableSnapshot("KR", DAY).orElseThrow())
            .usingRecursiveComparison()
            .withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
            .isEqualTo(korea().toSnapshot());
    }

    @Test
    void 같은_키의_정책은_한_번만_등록한다() {
        registrar.register(korea());

        assertThat(registrar.register(korea())).isFalse();
        assertThat(versionRepository.count()).isEqualTo(1);
    }

    @Test
    void 한국_정책은_해가_바뀌어도_끊기지_않고_이어진다() {
        reader.readAll().forEach(registrar::register);

        assertThat(seedKeyOn(LocalDate.of(2026, 12, 31))).isEqualTo("KR-2026-04");
        assertThat(seedKeyOn(LocalDate.of(2027, 1, 1))).isEqualTo("KR-2027-01");
        assertThat(seedKeyOn(LocalDate.of(2027, 6, 30))).isEqualTo("KR-2027-01");
        assertThat(policyReader.findApplicableVersion("KR", LocalDate.of(2027, 7, 1)))
            .as("관세법 제40조 개정이 시행되는 7월부터는 새 정책이 필요하다").isEmpty();
    }

    private String seedKeyOn(LocalDate date) {
        return policyReader.findApplicableVersion("KR", date).orElseThrow().getSeedKey();
    }

    @Test
    void 한국_2027년_상반기_정책은_2026년과_한도와_세율이_같다() {
        PolicySeed next = reader.readAll().stream().filter(seed -> seed.key().equals("KR-2027-01")).findFirst()
            .orElseThrow();

        assertThat(next.toSnapshot()).isEqualTo(korea().toSnapshot());
    }

    @Test
    void 시행_기간_밖에서는_쓰지_않는다() {
        registrar.register(korea());

        assertThat(policyReader.findApplicableVersion("KR", LocalDate.of(2026, 4, 23))).isEmpty();
        assertThat(policyReader.findApplicableVersion("KR", LocalDate.of(2026, 4, 24))).isPresent();
        assertThat(policyReader.findApplicableVersion("KR", LocalDate.of(2026, 12, 31))).isPresent();
        assertThat(policyReader.findApplicableVersion("KR", LocalDate.of(2027, 1, 1))).isEmpty();
    }

    @Test
    void 검토자_없이_승인하고_모든_출처에_원문_확인일을_남긴다() {
        registrar.register(korea());
        PolicyVersion version = policyReader.findApplicableVersion("KR", DAY).orElseThrow();

        assertThat(version.getStatus()).isEqualTo(VerificationStatus.VERIFIED);
        assertThat(version.getReviewedBy()).isNull();
        assertThat(version.getSeedKey()).isEqualTo("KR-2026-04");
        assertThat(version.getSources()).hasSameSizeAs(korea().sources())
            .allSatisfy(source -> assertThat(source.getVerifiedOn()).isEqualTo(korea().verifiedOn()));
    }

    @Test
    void 관리자가_낮춘_지원_수준은_덮어쓰지_않는다() {
        saveKorea(-1);
        CustomsJurisdiction kr = jurisdictionRepository.findByCode("KR").orElseThrow();
        coverageRepository.save(JurisdictionCoverage.builder()
            .jurisdiction(kr).category(ItemCategory.TOBACCO).level(CoverageLevel.GUIDE_ONLY).build());

        registrar.register(korea());

        assertThat(coverageRepository.findByJurisdictionAndCategory(kr, ItemCategory.TOBACCO).orElseThrow().getLevel())
            .isEqualTo(CoverageLevel.GUIDE_ONLY);
        assertThat(coverageRepository.findByJurisdictionAndCategory(kr, ItemCategory.LIQUOR).orElseThrow().getLevel())
            .isEqualTo(CoverageLevel.TAX_CALCULATION);
    }

    @Test
    void 이미_있는_관할의_절사_규칙과_다르면_등록하지_않는다() {
        saveKorea(0);

        assertThatThrownBy(() -> registrar.register(korea()))
            .isInstanceOf(GeneralException.class)
            .extracting(e -> ((GeneralException) e).getErrorCode())
            .isEqualTo(PolicyErrorCode.SNAPSHOT_MISMATCH);
    }

    @Test
    void 공식_출처가_없으면_등록하지_않는다() {
        PolicySeed source = korea();
        PolicySeed withoutSources = new PolicySeed(source.key(), source.effectiveFrom(), source.effectiveTo(),
            source.verifiedOn(), source.note(), source.jurisdiction(), source.coverage(), source.deductionOrder(),
            List.of(), source.allowanceRules(), source.taxSteps(), source.adjustments());

        assertThatThrownBy(() -> registrar.register(withoutSources))
            .isInstanceOf(GeneralException.class)
            .extracting(e -> ((GeneralException) e).getErrorCode())
            .isEqualTo(PolicyErrorCode.OFFICIAL_SOURCE_REQUIRED);
    }
}
