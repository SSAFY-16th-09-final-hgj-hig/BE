package com.segwanbiseo.server.domain.policy.controller;

import com.segwanbiseo.server.domain.policy.dto.request.OfficialSourceRequest;
import com.segwanbiseo.server.domain.policy.dto.request.PolicyApproveRequest;
import com.segwanbiseo.server.domain.policy.dto.request.PolicyReasonRequest;
import com.segwanbiseo.server.domain.policy.dto.response.PolicyDetailResponse;
import com.segwanbiseo.server.domain.policy.dto.response.PolicySummaryResponse;
import com.segwanbiseo.server.domain.policy.entity.VerificationStatus;
import com.segwanbiseo.server.domain.policy.service.PolicyAdminQueryService;
import com.segwanbiseo.server.domain.policy.service.PolicyReviewService;
import com.segwanbiseo.server.global.common.response.ApiResponse;
import com.segwanbiseo.server.global.common.response.PageResponse;
import com.segwanbiseo.server.global.security.AuthMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "정책 관리자 API", description = "면세 정책 후보의 검증·승인. ROLE_ADMIN 만 쓸 수 있고, "
    + "POLICY_ADMIN_ENABLED=true 일 때만 열린다")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/admin/policies")
@ConditionalOnProperty(prefix = "policy.admin", name = "enabled", havingValue = "true")
public class PolicyAdminController {

    private final PolicyAdminQueryService queryService;
    private final PolicyReviewService reviewService;

    @Operation(summary = "정책 버전 목록 조회 API", description = "최근에 등록한 순서")
    @GetMapping
    public ApiResponse<PageResponse<PolicySummaryResponse>> getPolicies(
        @Parameter(description = "관할 코드", example = "JP") @RequestParam(name = "jurisdiction", required = false)
        String jurisdiction,
        @Parameter(description = "검증 상태") @RequestParam(name = "status", required = false) VerificationStatus status,
        @Parameter(description = "페이지 (0부터)") @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
        @Parameter(description = "페이지 크기") @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100)
        int size
    ) {
        return ApiResponse.success(queryService.getPolicies(jurisdiction, status, page, size));
    }

    @Operation(summary = "정책 버전 상세 조회 API", description = "내용, 출처, 지금 쓰는 정책과의 차이, 작업 기록")
    @GetMapping("/{policyVersionId}")
    public ApiResponse<PolicyDetailResponse> getPolicy(@PathVariable("policyVersionId") Long policyVersionId) {
        return ApiResponse.success(queryService.getPolicy(policyVersionId));
    }

    @Operation(summary = "수집 원본 내려받기 API", description = "외부 사이트의 내용이므로 화면에 열지 않고 파일로 내려준다")
    @GetMapping(value = "/{policyVersionId}/sources/{sourceId}/raw",
        produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    public ResponseEntity<byte[]> getRawContent(@PathVariable("policyVersionId") Long policyVersionId,
                                                @PathVariable("sourceId") Long sourceId) {
        byte[] content = queryService.getRawContent(policyVersionId, sourceId);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename("policy-source-" + sourceId + ".bin").build().toString())
            .contentType(MediaType.APPLICATION_OCTET_STREAM)
            .body(content);
    }

    @Operation(summary = "공식 원문 추가 API", description = "승인하려면 공식 원문이 하나 이상 있어야 한다")
    @PostMapping("/{policyVersionId}/sources")
    public ApiResponse<PolicyDetailResponse> addSource(
        @AuthenticationPrincipal AuthMember authMember,
        @PathVariable("policyVersionId") Long policyVersionId,
        @Valid @RequestBody OfficialSourceRequest request
    ) {
        reviewService.addOfficialSource(authMember.memberId(), policyVersionId, request);
        return getPolicy(policyVersionId);
    }

    @Operation(summary = "검토 요청 API", description = "UNVERIFIED, EXTRACTED -> PENDING_REVIEW")
    @PostMapping("/{policyVersionId}/review-request")
    public ApiResponse<PolicyDetailResponse> requestReview(
        @AuthenticationPrincipal AuthMember authMember,
        @PathVariable("policyVersionId") Long policyVersionId
    ) {
        reviewService.requestReview(authMember.memberId(), policyVersionId);
        return getPolicy(policyVersionId);
    }

    @Operation(summary = "승인 API", description = "PENDING_REVIEW -> VERIFIED. 공식 원문과 대조한 뒤에만 승인한다. "
        + "먼저 시행 중이던 버전은 새 버전 시행 전날로 끝나고, 새 버전이 끝난 뒤에도 되살아나지 않는다")
    @PostMapping("/{policyVersionId}/approve")
    public ApiResponse<PolicyDetailResponse> approve(
        @AuthenticationPrincipal AuthMember authMember,
        @PathVariable("policyVersionId") Long policyVersionId,
        @Valid @RequestBody PolicyApproveRequest request
    ) {
        reviewService.approve(authMember.memberId(), policyVersionId, request);
        return getPolicy(policyVersionId);
    }

    @Operation(summary = "반려 API", description = "PENDING_REVIEW -> REJECTED. 고치려면 새 버전을 만든다")
    @PostMapping("/{policyVersionId}/reject")
    public ApiResponse<PolicyDetailResponse> reject(
        @AuthenticationPrincipal AuthMember authMember,
        @PathVariable("policyVersionId") Long policyVersionId,
        @Valid @RequestBody PolicyReasonRequest request
    ) {
        reviewService.reject(authMember.memberId(), policyVersionId, request.reason());
        return getPolicy(policyVersionId);
    }

    @Operation(summary = "사용 중지 API", description = "VERIFIED -> EXPIRED. 되돌릴 수 없으며 바로 계산에 쓰이지 않는다")
    @PostMapping("/{policyVersionId}/expire")
    public ApiResponse<PolicyDetailResponse> expire(
        @AuthenticationPrincipal AuthMember authMember,
        @PathVariable("policyVersionId") Long policyVersionId,
        @Valid @RequestBody PolicyReasonRequest request
    ) {
        reviewService.expire(authMember.memberId(), policyVersionId, request.reason());
        return getPolicy(policyVersionId);
    }
}
