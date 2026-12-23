package com.segwanbiseo.server.domain.policy.service;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.policy.dto.request.OfficialSourceRequest;
import com.segwanbiseo.server.domain.policy.dto.request.PolicyApproveRequest;
import com.segwanbiseo.server.domain.policy.entity.CoverageLevel;
import com.segwanbiseo.server.domain.policy.entity.CustomsJurisdiction;
import com.segwanbiseo.server.domain.policy.entity.JurisdictionCoverage;
import com.segwanbiseo.server.domain.policy.entity.PolicyAuditAction;
import com.segwanbiseo.server.domain.policy.entity.PolicyAuditLog;
import com.segwanbiseo.server.domain.policy.entity.PolicyVersion;
import com.segwanbiseo.server.domain.policy.entity.VerificationStatus;
import com.segwanbiseo.server.domain.policy.entity.source.PolicySource;
import com.segwanbiseo.server.domain.policy.entity.source.SourceType;
import com.segwanbiseo.server.domain.policy.event.PolicyChangedEvent;
import com.segwanbiseo.server.domain.policy.exception.PolicyErrorCode;
import com.segwanbiseo.server.domain.policy.mapper.PolicySnapshotMapper;
import com.segwanbiseo.server.domain.policy.repository.CustomsJurisdictionRepository;
import com.segwanbiseo.server.domain.policy.repository.JurisdictionCoverageRepository;
import com.segwanbiseo.server.domain.policy.repository.PolicyAuditLogRepository;
import com.segwanbiseo.server.domain.policy.repository.PolicyVersionRepository;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.time.LocalDateTime;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 정책 후보의 검토 요청·승인·반려와 그 기록.
 *
 * 같은 관할의 작업은 관할 행을 잠가 한 번에 하나씩 처리한다. 잠금을 기다린 뒤 앞 작업이 바꾼 값을 읽어야 하므로
 * READ_COMMITTED 를 쓴다 (MySQL 기본값은 기다리기 전의 값을 읽는다).
 */
@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
public class PolicyReviewService {

    private final CustomsJurisdictionRepository jurisdictionRepository;
    private final JurisdictionCoverageRepository coverageRepository;
    private final PolicyVersionRepository versionRepository;
    private final PolicyAuditLogRepository auditLogRepository;
    private final PolicyReader policyReader;
    private final PolicySnapshotMapper snapshotMapper;
    private final PolicyInspector inspector;
    private final ApplicationEventPublisher events;

    /**
     * 외부에서 수집한 후보에 관리자가 찾은 공식 원문을 붙인다
     */
    public void addOfficialSource(Long adminId, Long policyVersionId, OfficialSourceRequest request) {
        events.publishEvent(new PolicyChangedEvent());  // 커밋된 뒤 세액 계산용 정책 캐시를 비운다
        PolicyVersion version = getForUpdate(policyVersionId);
        version.addSource(PolicySource.builder()
            .policyVersion(version)
            .sourceType(SourceType.OFFICIAL)
            .title(request.title())
            .url(request.url())
            .citation(request.citation())
            .collectedAt(LocalDateTime.now())
            .build());
        record(adminId, version, PolicyAuditAction.SOURCE_ADDED, request.url());
    }

    public void requestReview(Long adminId, Long policyVersionId) {
        PolicyVersion version = getForUpdate(policyVersionId);
        version.submitForReview();
        record(adminId, version, PolicyAuditAction.REVIEW_REQUESTED, null);
    }

    /**
     * 승인하면 시행 시작일부터 계산에 쓰인다. 먼저 시행 중이던 버전은 규칙을 고치지 않고 시행만 끝낸다.
     */
    public void approve(Long adminId, Long policyVersionId, PolicyApproveRequest request) {
        events.publishEvent(new PolicyChangedEvent());  // 커밋된 뒤 세액 계산용 정책 캐시를 비운다
        PolicyVersion version = getForUpdate(policyVersionId);
        version.approve(adminId, LocalDateTime.now(), request.note());

        PolicySnapshot policy = snapshotMapper.toSnapshot(version,
            policyReader.memberCountries(version.getJurisdiction()));
        if (inspector.findCalculationError(policy).isPresent()) {
            throw new GeneralException(PolicyErrorCode.POLICY_NOT_CALCULABLE);
        }
        Map<ItemCategory, CoverageLevel> levels =
            PolicyInspector.levels(coverageRepository.findAllByJurisdiction(version.getJurisdiction()));
        levels.putAll(request.coverages());
        if (!inspector.supports(policy, levels)) {
            throw new GeneralException(PolicyErrorCode.COVERAGE_WITHOUT_RULES);
        }

        record(adminId, version, PolicyAuditAction.APPROVED, request.note());
        finishPreviousVersions(adminId, version);
        request.coverages().forEach((category, level) -> changeCoverage(adminId, version, category, level));
    }

    public void reject(Long adminId, Long policyVersionId, String reason) {
        events.publishEvent(new PolicyChangedEvent());  // 커밋된 뒤 세액 계산용 정책 캐시를 비운다
        PolicyVersion version = getForUpdate(policyVersionId);
        version.reject(adminId, LocalDateTime.now(), reason);
        record(adminId, version, PolicyAuditAction.REJECTED, reason);
    }

    /**
     * 승인한 정책의 사용을 멈춘다. 이 버전을 쓰던 기간은 다른 승인된 버전이 없으면 계산하지 않는다.
     */
    public void expire(Long adminId, Long policyVersionId, String reason) {
        events.publishEvent(new PolicyChangedEvent());  // 커밋된 뒤 세액 계산용 정책 캐시를 비운다
        PolicyVersion version = getForUpdate(policyVersionId);
        version.expire();
        record(adminId, version, PolicyAuditAction.EXPIRED, reason);
    }

    /**
     * 새 버전보다 먼저 시작한 버전은 전날까지로 끝내고, 같은 날 시작한 버전은 새 버전이 대신하므로 사용을 멈춘다.
     * 더 늦게 시작하는 버전은 그 날부터 우선하므로 그대로 둔다.
     */
    private void finishPreviousVersions(Long adminId, PolicyVersion approved) {
        for (PolicyVersion previous : versionRepository.findAllByJurisdictionAndStatusOrderByVersionNoAsc(
            approved.getJurisdiction(), VerificationStatus.VERIFIED)) {
            String reason = "버전 " + approved.getVersionNo() + " 승인";
            if (previous.getId().equals(approved.getId())) {
                continue;
            }
            if (previous.getEffectiveFrom().equals(approved.getEffectiveFrom())) {
                previous.expire();
                record(adminId, previous, PolicyAuditAction.EXPIRED, reason);
            } else if (previous.isEffectiveOn(approved.getEffectiveFrom())) {
                String before = previous.getEffectiveTo() == null ? "없음" : previous.getEffectiveTo().toString();
                previous.closeBefore(approved.getEffectiveFrom());
                record(adminId, previous, PolicyAuditAction.PERIOD_CLOSED,
                    reason + ", 시행 종료일 " + before + " -> " + previous.getEffectiveTo());
            }
        }
    }

    private void changeCoverage(Long adminId, PolicyVersion version, ItemCategory category, CoverageLevel level) {
        CustomsJurisdiction jurisdiction = version.getJurisdiction();
        JurisdictionCoverage coverage = coverageRepository.findByJurisdictionAndCategory(jurisdiction, category)
            .orElseGet(() -> coverageRepository.save(JurisdictionCoverage.builder()
                .jurisdiction(jurisdiction).category(category).level(CoverageLevel.UNSUPPORTED).build()));
        if (coverage.getLevel() == level) {
            return;
        }
        record(adminId, version, PolicyAuditAction.COVERAGE_CHANGED,
            category + " " + coverage.getLevel() + " -> " + level);
        coverage.changeLevel(level);
    }

    private PolicyVersion getForUpdate(Long policyVersionId) {
        jurisdictionRepository.findByVersionIdForUpdate(policyVersionId)
            .orElseThrow(() -> new GeneralException(PolicyErrorCode.POLICY_VERSION_NOT_FOUND));
        return versionRepository.findById(policyVersionId).orElseThrow();
    }

    private void record(Long adminId, PolicyVersion version, PolicyAuditAction action, String detail) {
        auditLogRepository.save(PolicyAuditLog.builder()
            .policyVersionId(version.getId()).action(action).adminId(adminId).detail(detail).build());
    }
}
