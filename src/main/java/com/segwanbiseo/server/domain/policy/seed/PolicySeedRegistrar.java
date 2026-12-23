package com.segwanbiseo.server.domain.policy.seed;

import com.segwanbiseo.server.domain.policy.entity.CustomsJurisdiction;
import com.segwanbiseo.server.domain.policy.entity.JurisdictionCountry;
import com.segwanbiseo.server.domain.policy.entity.JurisdictionCoverage;
import com.segwanbiseo.server.domain.policy.entity.PolicyVersion;
import com.segwanbiseo.server.domain.policy.entity.source.PolicySource;
import com.segwanbiseo.server.domain.policy.entity.source.SourceType;
import com.segwanbiseo.server.domain.policy.event.PolicyChangedEvent;
import com.segwanbiseo.server.domain.policy.repository.CustomsJurisdictionRepository;
import com.segwanbiseo.server.domain.policy.repository.JurisdictionCountryRepository;
import com.segwanbiseo.server.domain.policy.repository.JurisdictionCoverageRepository;
import com.segwanbiseo.server.domain.policy.repository.PolicyVersionRepository;
import com.segwanbiseo.server.domain.policy.service.PolicyVersionService;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 정책 데이터 파일 하나를 승인된 버전으로 등록한다. 중간에 실패하면 전부 되돌린다.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class PolicySeedRegistrar {

    private final CustomsJurisdictionRepository jurisdictionRepository;
    private final JurisdictionCountryRepository countryRepository;
    private final JurisdictionCoverageRepository coverageRepository;
    private final PolicyVersionRepository versionRepository;
    private final PolicyVersionService versionService;
    private final ApplicationEventPublisher events;

    /**
     * @return 새로 등록했으면 true, 이미 등록한 키면 false
     */
    public boolean register(PolicySeed seed) {
        if (versionRepository.existsBySeedKey(seed.key())) {
            return false;
        }
        CustomsJurisdiction jurisdiction = jurisdictionRepository.findByCode(seed.jurisdiction().code())
            .orElseGet(() -> createJurisdiction(seed.jurisdiction()));
        addMissingCountries(jurisdiction, seed);
        addMissingCoverage(jurisdiction, seed);

        PolicyVersion version = versionService.createDraft(jurisdiction.getCode(), seed.effectiveFrom(),
            seed.effectiveTo(), seed.deductionOrder());
        seed.sources().forEach(source -> version.addSource(PolicySource.builder()
            .policyVersion(version)
            .sourceType(SourceType.OFFICIAL)
            .title(source.title())
            .url(source.url())
            .citation(source.citation())
            .collectedAt(seed.verifiedOn().atStartOfDay())
            .build()));
        versionService.addRules(version, seed.toSnapshot());
        version.submitForReview();
        version.approveSeed(seed.key(), seed.verifiedOn(), LocalDateTime.now(), seed.note());
        events.publishEvent(new PolicyChangedEvent());  // 커밋된 뒤 세액 계산용 정책 캐시를 비운다
        return true;
    }

    private CustomsJurisdiction createJurisdiction(PolicySeed.Jurisdiction source) {
        return jurisdictionRepository.save(CustomsJurisdiction.builder()
            .code(source.code())
            .name(source.name())
            .limitCurrency(source.limitCurrency())
            .taxCurrency(source.taxCurrency())
            .roundingScale(source.rounding().scale())
            .roundingMode(source.rounding().mode())
            .roundingUnit(source.rounding().unit())
            .build());
    }

    private void addMissingCountries(CustomsJurisdiction jurisdiction, PolicySeed seed) {
        seed.jurisdiction().countries().stream()
            .filter(country -> countryRepository.findByCountryCode(country).isEmpty())
            .forEach(country -> countryRepository.save(JurisdictionCountry.builder()
                .jurisdiction(jurisdiction)
                .countryCode(country)
                .build()));
    }

    /**
     * 이미 정한 지원 수준은 바꾸지 않는다 (관리자가 낮춘 값을 되돌리지 않도록)
     */
    private void addMissingCoverage(CustomsJurisdiction jurisdiction, PolicySeed seed) {
        seed.coverage().forEach((category, level) -> {
            if (coverageRepository.findByJurisdictionAndCategory(jurisdiction, category).isEmpty()) {
                coverageRepository.save(JurisdictionCoverage.builder()
                    .jurisdiction(jurisdiction)
                    .category(category)
                    .level(level)
                    .build());
            }
        });
    }
}
