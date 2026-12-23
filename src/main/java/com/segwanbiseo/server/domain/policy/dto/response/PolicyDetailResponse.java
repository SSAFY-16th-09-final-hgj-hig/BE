package com.segwanbiseo.server.domain.policy.dto.response;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.policy.entity.CoverageLevel;
import com.segwanbiseo.server.domain.policy.entity.PolicyAuditAction;
import com.segwanbiseo.server.domain.policy.entity.PolicyAuditLog;
import com.segwanbiseo.server.domain.policy.entity.source.PolicySource;
import com.segwanbiseo.server.domain.policy.entity.source.SourceType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public record PolicyDetailResponse(
    @Schema(description = "기본 정보") PolicySummaryResponse summary,
    @Schema(description = "정책 내용 (한도 규칙, 세금 단계, 감면·가산)") PolicySnapshot policy,
    @Schema(description = "계산에 쓸 수 없는 이유. 값이 있으면 승인할 수 없다 (문제가 없으면 null)") String calculationError,
    @Schema(description = "관할의 현재 카테고리별 지원 수준") Map<ItemCategory, CoverageLevel> coverages,
    @Schema(description = "출처") List<SourceResponse> sources,
    @Schema(description = "비교한 정책: 후보의 시행 시작일에 지금 쓰이는 승인된 정책 (없으면 null)")
    PolicySummaryResponse comparedWith,
    @Schema(description = "비교한 정책과 다른 점 (비교할 정책이 없으면 비어 있음)") List<PolicyChangeResponse> changes,
    @Schema(description = "관리자 작업 기록") List<AuditLogResponse> auditLogs
) {

    public record SourceResponse(
        @Schema(description = "출처 id", example = "7") Long sourceId,
        @Schema(description = "출처 종류. OFFICIAL 만 승인 근거가 된다", example = "GAB") SourceType type,
        @Schema(description = "제목") String title,
        @Schema(description = "주소") String url,
        @Schema(description = "근거 조문") String citation,
        @Schema(description = "제공처가 밝힌 확인일 (승인 근거가 아님)") LocalDate providerCheckedOn,
        @Schema(description = "우리가 원문과 대조한 날") LocalDate verifiedOn,
        @Schema(description = "수집 시각") LocalDateTime collectedAt,
        @Schema(description = "라이선스") String license,
        @Schema(description = "저작자 표시 문구") String attribution,
        @Schema(description = "보관한 원본을 내려받을 수 있는지", example = "true") boolean rawContentAvailable
    ) {

        public static SourceResponse from(PolicySource source) {
            return new SourceResponse(source.getId(), source.getSourceType(), source.getTitle(), source.getUrl(),
                source.getCitation(), source.getProviderCheckedOn(), source.getVerifiedOn(), source.getCollectedAt(),
                source.getLicense(), source.getAttribution(), source.getRawSnapshot() != null);
        }
    }

    public record AuditLogResponse(
        @Schema(description = "작업", example = "APPROVED") PolicyAuditAction action,
        @Schema(description = "관리자 회원 id", example = "1") Long adminId,
        @Schema(description = "바뀐 내용이나 사유") String detail,
        @Schema(description = "작업 시각") LocalDateTime createdAt
    ) {

        public static AuditLogResponse from(PolicyAuditLog log) {
            return new AuditLogResponse(log.getAction(), log.getAdminId(), log.getDetail(), log.getCreatedAt());
        }
    }
}
