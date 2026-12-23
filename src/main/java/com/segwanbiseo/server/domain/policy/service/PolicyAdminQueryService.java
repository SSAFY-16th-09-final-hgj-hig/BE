package com.segwanbiseo.server.domain.policy.service;

import com.segwanbiseo.server.domain.policy.dto.response.PolicyDetailResponse;
import com.segwanbiseo.server.domain.policy.dto.response.PolicySummaryResponse;
import com.segwanbiseo.server.domain.policy.entity.PolicyVersion;
import com.segwanbiseo.server.domain.policy.entity.VerificationStatus;
import com.segwanbiseo.server.domain.policy.exception.PolicyErrorCode;
import com.segwanbiseo.server.domain.policy.mapper.PolicySnapshotMapper;
import com.segwanbiseo.server.domain.policy.repository.JurisdictionCoverageRepository;
import com.segwanbiseo.server.domain.policy.repository.PolicyAuditLogRepository;
import com.segwanbiseo.server.domain.policy.repository.PolicyVersionRepository;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.global.common.response.PageResponse;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자용 정책 후보 조회
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PolicyAdminQueryService {

    private final PolicyVersionRepository versionRepository;
    private final JurisdictionCoverageRepository coverageRepository;
    private final PolicyAuditLogRepository auditLogRepository;
    private final PolicyReader policyReader;
    private final PolicySnapshotMapper snapshotMapper;
    private final PolicyInspector inspector;
    private final RawSourceService rawSourceService;

    public PageResponse<PolicySummaryResponse> getPolicies(String jurisdictionCode, VerificationStatus status,
                                                           int page, int size) {
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        return PageResponse.of(versionRepository.search(jurisdictionCode, status, pageRequest),
            PolicySummaryResponse::from);
    }

    public PolicyDetailResponse getPolicy(Long policyVersionId) {
        PolicyVersion version = getVersion(policyVersionId);
        PolicySnapshot policy = toSnapshot(version);
        PolicyVersion current = policyReader
            .findApplicableVersion(version.getJurisdiction().getCode(), version.getEffectiveFrom())
            .filter(applicable -> !applicable.getId().equals(version.getId()))
            .orElse(null);
        return new PolicyDetailResponse(
            PolicySummaryResponse.from(version),
            policy,
            inspector.findCalculationError(policy).orElse(null),
            PolicyInspector.levels(coverageRepository.findAllByJurisdiction(version.getJurisdiction())),
            version.getSources().stream().map(PolicyDetailResponse.SourceResponse::from).toList(),
            current == null ? null : PolicySummaryResponse.from(current),
            current == null ? List.of() : PolicyDiff.between(toSnapshot(current), policy),
            auditLogRepository.findAllByPolicyVersionIdOrderByIdAsc(policyVersionId).stream()
                .map(PolicyDetailResponse.AuditLogResponse::from).toList());
    }

    /**
     * 수집할 때 보관한 원본
     */
    public byte[] getRawContent(Long policyVersionId, Long sourceId) {
        return getVersion(policyVersionId).getSources().stream()
            .filter(source -> source.getId().equals(sourceId) && source.getRawSnapshot() != null)
            .findFirst()
            .map(source -> rawSourceService.readContent(source.getRawSnapshot()))
            .orElseThrow(() -> new GeneralException(PolicyErrorCode.RAW_SOURCE_NOT_FOUND));
    }

    private PolicyVersion getVersion(Long policyVersionId) {
        return versionRepository.findById(policyVersionId)
            .orElseThrow(() -> new GeneralException(PolicyErrorCode.POLICY_VERSION_NOT_FOUND));
    }

    private PolicySnapshot toSnapshot(PolicyVersion version) {
        return snapshotMapper.toSnapshot(version, policyReader.memberCountries(version.getJurisdiction()));
    }
}
