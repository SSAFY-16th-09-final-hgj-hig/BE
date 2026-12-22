package com.segwanbiseo.server.domain.policy.entity;

import java.util.EnumSet;
import java.util.Set;

/**
 * 정책 버전 데이터의 검증 상태. 계산에는 VERIFIED 만 쓴다.
 *
 * <pre>
 * UNVERIFIED ─┬─> EXTRACTED ─┐
 *             └──────────────┴─> PENDING_REVIEW ─┬─> VERIFIED ─> EXPIRED
 *                                                └─> REJECTED
 * </pre>
 * 외부 수집 데이터는 자동으로 EXTRACTED 까지만 올라가고, VERIFIED 는 사람이 공식 원문을 확인해 승인할 때만 된다.
 */
public enum VerificationStatus {
    UNVERIFIED,      // 입력만 됨
    EXTRACTED,       // 외부 소스에서 구조화해 추출함 (외부의 "verified" 표시와 무관)
    PENDING_REVIEW,  // 검토 요청됨
    VERIFIED,        // 공식 원문과 대조해 승인됨 -> 계산에 사용
    REJECTED,        // 검토에서 반려됨 (수정하려면 새 버전을 만든다)
    EXPIRED;         // 승인됐지만 더 이상 쓰지 않음

    public boolean canTransitionTo(VerificationStatus target) {
        return nextStatuses().contains(target);
    }

    /**
     * 규칙을 추가·수정할 수 있는 상태 (승인 이후에는 고치지 않고 새 버전을 만든다)
     */
    public boolean isEditable() {
        return this == UNVERIFIED || this == EXTRACTED || this == PENDING_REVIEW;
    }

    private Set<VerificationStatus> nextStatuses() {
        return switch (this) {
            case UNVERIFIED -> EnumSet.of(EXTRACTED, PENDING_REVIEW);
            case EXTRACTED -> EnumSet.of(PENDING_REVIEW);
            case PENDING_REVIEW -> EnumSet.of(VERIFIED, REJECTED);
            case VERIFIED -> EnumSet.of(EXPIRED);
            case REJECTED, EXPIRED -> EnumSet.noneOf(VerificationStatus.class);
        };
    }
}
