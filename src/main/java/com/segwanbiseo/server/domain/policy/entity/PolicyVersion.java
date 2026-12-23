package com.segwanbiseo.server.domain.policy.entity;

import com.segwanbiseo.server.domain.policy.entity.rule.PolicyAllowanceRule;
import com.segwanbiseo.server.domain.policy.entity.rule.PolicyTaxAdjustment;
import com.segwanbiseo.server.domain.policy.entity.rule.PolicyTaxStep;
import com.segwanbiseo.server.domain.policy.entity.source.PolicySource;
import com.segwanbiseo.server.domain.policy.exception.PolicyErrorCode;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeductionOrder;
import com.segwanbiseo.server.global.common.entity.BaseTimeEntity;
import com.segwanbiseo.server.global.exception.GeneralException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 관할 정책 한 벌의 버전. 정책이 바뀌면 기존 버전을 고치지 않고 새 버전을 만든다 (이력 보존).
 */
@Getter
@Entity
@Table(
    name = "policy_version",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_policy_version_jurisdiction_no", columnNames = {"jurisdiction_id", "version_no"}),
        @UniqueConstraint(name = "uk_policy_version_seed_key", columnNames = "seed_key")
    },
    indexes = @Index(name = "idx_policy_version_lookup", columnList = "jurisdiction_id, status, effective_from")
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PolicyVersion extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "policy_version_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "jurisdiction_id", nullable = false)
    private CustomsJurisdiction jurisdiction;

    // 관할 안에서 1 부터 증가
    @Column(nullable = false)
    private int versionNo;

    @Column(nullable = false)
    private LocalDate effectiveFrom;

    // NULL 이면 종료일 없음
    private LocalDate effectiveTo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private VerificationStatus status;

    // 기본 공제를 물품에 배분하는 순서
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private DeductionOrder deductionOrder;

    // 코드로 등록한 정책의 키 (예: KR-2026-04). 관리자가 만든 버전은 NULL. 같은 정책을 두 번 등록하지 않게 한다
    @Column(length = 50)
    private String seedKey;

    // 승인·반려한 관리자 회원 ID (코드로 등록해 승인된 버전은 NULL)
    private Long reviewedBy;

    private LocalDateTime reviewedAt;

    @Column(length = 500)
    private String reviewNote;

    @OneToMany(mappedBy = "policyVersion", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<PolicyAllowanceRule> allowanceRules = new ArrayList<>();

    @OneToMany(mappedBy = "policyVersion", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<PolicyTaxStep> taxSteps = new ArrayList<>();

    @OneToMany(mappedBy = "policyVersion", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<PolicyTaxAdjustment> adjustments = new ArrayList<>();

    @OneToMany(mappedBy = "policyVersion", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<PolicySource> sources = new ArrayList<>();

    @Builder
    private PolicyVersion(CustomsJurisdiction jurisdiction, int versionNo, LocalDate effectiveFrom,
                          LocalDate effectiveTo, DeductionOrder deductionOrder) {
        validatePeriod(effectiveFrom, effectiveTo);
        this.jurisdiction = jurisdiction;
        this.versionNo = versionNo;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
        this.deductionOrder = deductionOrder;
        this.status = VerificationStatus.UNVERIFIED;
    }

    public boolean isEffectiveOn(LocalDate date) {
        return !date.isBefore(effectiveFrom) && (effectiveTo == null || !date.isAfter(effectiveTo));
    }

    /**
     * 외부 소스에서 추출한 데이터로 표시한다. 외부 데이터는 자동으로 여기까지만 올라간다.
     */
    public void markExtracted() {
        transitionTo(VerificationStatus.EXTRACTED);
    }

    public void submitForReview() {
        transitionTo(VerificationStatus.PENDING_REVIEW);
    }

    /**
     * 승인: 검토 요청 상태이고, 공식 원문 출처가 하나 이상 있어야 한다.
     * 외부 데이터셋(GAB, Visamundi)만 근거로는 승인할 수 없다. 공식 출처에는 검증일을 기록한다.
     */
    public void approve(Long reviewerId, LocalDateTime at) {
        approve(reviewerId, at, null);
    }

    public void approve(Long reviewerId, LocalDateTime at, String note) {
        if (reviewerId != null && at != null && status.canTransitionTo(VerificationStatus.VERIFIED)
            && sources.stream().noneMatch(PolicySource::isOfficial)) {
            throw new GeneralException(PolicyErrorCode.OFFICIAL_SOURCE_REQUIRED);
        }
        review(VerificationStatus.VERIFIED, reviewerId, at, note);
        sources.stream()
            .filter(PolicySource::isOfficial)
            .forEach(source -> source.markVerified(at.toLocalDate()));
    }

    /**
     * 코드로 등록한 정책의 승인. 관리자 대신 코드 리뷰에서 공식 원문 대조를 확인한 데이터에만 쓴다.
     *
     * @param verifiedOn 원문과 대조한 날
     */
    public void approveSeed(String seedKey, LocalDate verifiedOn, LocalDateTime at, String note) {
        if (sources.stream().noneMatch(PolicySource::isOfficial)) {
            throw new GeneralException(PolicyErrorCode.OFFICIAL_SOURCE_REQUIRED);
        }
        transitionTo(VerificationStatus.VERIFIED);
        this.seedKey = seedKey;
        this.reviewedAt = at;
        this.reviewNote = note;
        sources.stream().filter(PolicySource::isOfficial).forEach(source -> source.markVerified(verifiedOn));
    }

    public void reject(Long reviewerId, LocalDateTime at, String note) {
        review(VerificationStatus.REJECTED, reviewerId, at, note);
    }

    public void expire() {
        transitionTo(VerificationStatus.EXPIRED);
    }

    /**
     * 새 버전이 시행되기 전날로 시행을 끝낸다. 규칙은 그대로라 그 전에 입국한 여행은 계속 이 버전으로 계산한다.
     */
    public void closeBefore(LocalDate nextEffectiveFrom) {
        if (status != VerificationStatus.VERIFIED) {
            throw new GeneralException(PolicyErrorCode.INVALID_STATUS_TRANSITION);
        }
        LocalDate lastDay = nextEffectiveFrom.minusDays(1);
        validatePeriod(effectiveFrom, lastDay);
        this.effectiveTo = lastDay;
    }

    public List<PolicyAllowanceRule> getAllowanceRules() {
        return Collections.unmodifiableList(allowanceRules);
    }

    public List<PolicyTaxStep> getTaxSteps() {
        return Collections.unmodifiableList(taxSteps);
    }

    public List<PolicyTaxAdjustment> getAdjustments() {
        return Collections.unmodifiableList(adjustments);
    }

    public List<PolicySource> getSources() {
        return Collections.unmodifiableList(sources);
    }

    public void addSource(PolicySource source) {
        checkEditable();
        checkOwner(source.getPolicyVersion());
        source.assignSortOrder(sources.size());
        sources.add(source);
    }

    /**
     * 승인 전 버전에만 추가할 수 있다. 입력 순서를 그대로 보존한다.
     */
    public void addAllowanceRule(PolicyAllowanceRule rule) {
        checkEditable();
        checkOwner(rule.getPolicyVersion());
        rule.assignSortOrder(allowanceRules.size());
        allowanceRules.add(rule);
    }

    public void addTaxStep(PolicyTaxStep step) {
        checkEditable();
        checkOwner(step.getPolicyVersion());
        step.assignSortOrder(taxSteps.size());
        taxSteps.add(step);
    }

    public void addAdjustment(PolicyTaxAdjustment adjustment) {
        checkEditable();
        checkOwner(adjustment.getPolicyVersion());
        adjustment.assignSortOrder(adjustments.size());
        adjustments.add(adjustment);
    }

    /**
     * 규칙을 추가·수정하기 전에 호출한다
     */
    public void checkEditable() {
        if (!status.isEditable()) {
            throw new GeneralException(PolicyErrorCode.POLICY_NOT_EDITABLE);
        }
    }

    private void review(VerificationStatus target, Long reviewerId, LocalDateTime at, String note) {
        if (reviewerId == null || at == null) {
            throw new GeneralException(PolicyErrorCode.REVIEWER_REQUIRED);
        }
        transitionTo(target);
        this.reviewedBy = reviewerId;
        this.reviewedAt = at;
        this.reviewNote = note;
    }

    private void transitionTo(VerificationStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new GeneralException(PolicyErrorCode.INVALID_STATUS_TRANSITION);
        }
        this.status = target;
    }

    private void checkOwner(PolicyVersion owner) {
        if (owner != this) {
            throw new IllegalArgumentException("다른 정책 버전에 속한 규칙은 추가할 수 없습니다.");
        }
    }

    private static void validatePeriod(LocalDate from, LocalDate to) {
        if (from == null || (to != null && to.isBefore(from))) {
            throw new GeneralException(PolicyErrorCode.INVALID_EFFECTIVE_PERIOD);
        }
    }
}
