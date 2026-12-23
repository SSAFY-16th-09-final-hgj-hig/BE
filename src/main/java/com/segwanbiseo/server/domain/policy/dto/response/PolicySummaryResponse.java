package com.segwanbiseo.server.domain.policy.dto.response;

import com.segwanbiseo.server.domain.policy.entity.PolicyVersion;
import com.segwanbiseo.server.domain.policy.entity.VerificationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record PolicySummaryResponse(
    @Schema(description = "정책 버전 id", example = "3") Long policyVersionId,
    @Schema(description = "관할 코드", example = "JP") String jurisdictionCode,
    @Schema(description = "관할 이름", example = "일본") String jurisdictionName,
    @Schema(description = "관할 안의 버전 번호", example = "2") int versionNo,
    @Schema(description = "검증 상태", example = "PENDING_REVIEW") VerificationStatus status,
    @Schema(description = "시행 시작일", example = "2027-01-01") LocalDate effectiveFrom,
    @Schema(description = "시행 종료일 (정해지지 않았으면 null)") LocalDate effectiveTo,
    @Schema(description = "승인·반려한 관리자 회원 id (코드로 등록한 정책은 null)", example = "1") Long reviewedBy,
    @Schema(description = "승인·반려 시각") LocalDateTime reviewedAt,
    @Schema(description = "검토 의견이나 반려 사유") String reviewNote,
    @Schema(description = "등록 시각") LocalDateTime createdAt
) {

    public static PolicySummaryResponse from(PolicyVersion version) {
        return new PolicySummaryResponse(version.getId(), version.getJurisdiction().getCode(),
            version.getJurisdiction().getName(), version.getVersionNo(), version.getStatus(),
            version.getEffectiveFrom(), version.getEffectiveTo(), version.getReviewedBy(), version.getReviewedAt(),
            version.getReviewNote(), version.getCreatedAt());
    }
}
