package com.segwanbiseo.server.domain.policy.entity;

import com.segwanbiseo.server.domain.policy.exception.PolicyErrorCode;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeductionOrder;
import com.segwanbiseo.server.global.common.entity.BaseTimeEntity;
import com.segwanbiseo.server.global.exception.GeneralException;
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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
    uniqueConstraints = @UniqueConstraint(name = "uk_policy_version_jurisdiction_no",
        columnNames = {"jurisdiction_id", "version_no"}),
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

    // 승인·반려한 관리자 회원 ID
    private Long reviewedBy;

    private LocalDateTime reviewedAt;

    @Column(length = 500)
    private String reviewNote;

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

    public void approve(Long reviewerId, LocalDateTime at) {
        review(VerificationStatus.VERIFIED, reviewerId, at, null);
    }

    public void reject(Long reviewerId, LocalDateTime at, String note) {
        review(VerificationStatus.REJECTED, reviewerId, at, note);
    }

    public void expire() {
        transitionTo(VerificationStatus.EXPIRED);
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

    private static void validatePeriod(LocalDate from, LocalDate to) {
        if (from == null || (to != null && to.isBefore(from))) {
            throw new GeneralException(PolicyErrorCode.INVALID_EFFECTIVE_PERIOD);
        }
    }
}
