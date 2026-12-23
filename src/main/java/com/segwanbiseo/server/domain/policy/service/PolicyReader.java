package com.segwanbiseo.server.domain.policy.service;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.policy.entity.CoverageLevel;
import com.segwanbiseo.server.domain.policy.entity.CustomsJurisdiction;
import com.segwanbiseo.server.domain.policy.entity.JurisdictionCountry;
import com.segwanbiseo.server.domain.policy.entity.JurisdictionCoverage;
import com.segwanbiseo.server.domain.policy.entity.PolicyVersion;
import com.segwanbiseo.server.domain.policy.entity.VerificationStatus;
import com.segwanbiseo.server.domain.policy.exception.PolicyErrorCode;
import com.segwanbiseo.server.domain.policy.mapper.PolicySnapshotMapper;
import com.segwanbiseo.server.domain.policy.repository.CustomsJurisdictionRepository;
import com.segwanbiseo.server.domain.policy.repository.JurisdictionCountryRepository;
import com.segwanbiseo.server.domain.policy.repository.JurisdictionCoverageRepository;
import com.segwanbiseo.server.domain.policy.repository.PolicyVersionRepository;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 정책 조회 공통 컴포넌트 (세액 API, 관리자 API, 수집 배치에서 사용)
 */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PolicyReader {

    private final CustomsJurisdictionRepository jurisdictionRepository;
    private final JurisdictionCountryRepository countryRepository;
    private final JurisdictionCoverageRepository coverageRepository;
    private final PolicyVersionRepository versionRepository;
    private final PolicySnapshotMapper snapshotMapper;

    public CustomsJurisdiction getJurisdiction(String code) {
        return jurisdictionRepository.findByCode(code)
            .orElseThrow(() -> new GeneralException(PolicyErrorCode.JURISDICTION_NOT_FOUND));
    }

    /**
     * 국가가 속한 관할 (예: FR -> EU). 매핑이 없으면 비어 있다.
     */
    public Optional<CustomsJurisdiction> findJurisdictionByCountry(String countryCode) {
        return countryRepository.findByCountryCode(countryCode).map(JurisdictionCountry::getJurisdiction);
    }

    /**
     * 계산에 쓸 버전: 승인(VERIFIED)됐고 기준일에 시행 중인 버전 중 가장 최근 것.
     * 미승인·반려·만료 버전과 시행 기간 밖의 버전은 반환하지 않는다.
     */
    public Optional<PolicyVersion> findApplicableVersion(String jurisdictionCode, LocalDate date) {
        return versionRepository.findEffective(jurisdictionCode, VerificationStatus.VERIFIED, date).stream()
            .findFirst();
    }

    /**
     * 관할의 승인된 버전 전체. 시행 시작일, 버전 번호가 큰 순서 (기준일을 가리지 않는다)
     */
    public List<PolicyVersion> findVerifiedVersions(String jurisdictionCode) {
        return versionRepository.findAllByJurisdictionCode(jurisdictionCode, VerificationStatus.VERIFIED);
    }

    /**
     * 계산 엔진 입력: 승인됐고 기준일에 시행 중인 버전을 엔진 입력으로 바꾼다. 쓸 수 있는 버전이 없으면 비어 있다.
     */
    public Optional<PolicySnapshot> findApplicableSnapshot(String jurisdictionCode, LocalDate date) {
        return findApplicableVersion(jurisdictionCode, date)
            .map(this::toSnapshot);
    }

    public PolicySnapshot toSnapshot(PolicyVersion version) {
        return snapshotMapper.toSnapshot(version, memberCountries(version.getJurisdiction()));
    }

    /**
     * 관할에 속한 국가 코드
     */
    public List<String> memberCountries(CustomsJurisdiction jurisdiction) {
        return countryRepository.findAllByJurisdiction(jurisdiction).stream()
            .map(JurisdictionCountry::getCountryCode)
            .toList();
    }

    /**
     * 관할×카테고리 지원 수준. 등록되지 않았으면 미지원.
     */
    public CoverageLevel coverageOf(CustomsJurisdiction jurisdiction, ItemCategory category) {
        return coverageRepository.findByJurisdictionAndCategory(jurisdiction, category)
            .map(JurisdictionCoverage::getLevel)
            .orElse(CoverageLevel.UNSUPPORTED);
    }
}
