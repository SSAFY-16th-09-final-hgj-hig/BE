package com.segwanbiseo.server.domain.tax.controller;

import com.segwanbiseo.server.domain.tax.dto.response.AllowanceResponse;
import com.segwanbiseo.server.domain.tax.dto.response.TaxEstimateResponse;
import com.segwanbiseo.server.domain.tax.dto.response.TaxSplitResponse;
import com.segwanbiseo.server.domain.tax.service.TaxService;
import com.segwanbiseo.server.global.common.response.ApiResponse;
import com.segwanbiseo.server.global.security.AuthMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "세액 API", description = "여행별 면세 한도, 예상 세액, 수취자별 분배. 조회할 때마다 현재 품목으로 다시 계산한다. "
    + "basis.confirmed 가 false 면 금액이 확정되지 않은 것이므로 안내(notices)와 제외 품목(excludedItems)을 함께 보여줘야 한다")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/trips/{tripId}")
public class TaxController {

    private final TaxService taxService;

    @Operation(summary = "면세 한도 조회 API (X1)", description = "입국 국가의 기본·별도 한도별 사용량, 잔여량, 초과 여부")
    @GetMapping("/allowance")
    public ApiResponse<AllowanceResponse> getAllowance(
        @AuthenticationPrincipal AuthMember authMember,
        @Parameter(description = "여행 id") @PathVariable("tripId") Long tripId
    ) {
        return ApiResponse.success(taxService.getAllowance(authMember.memberId(), tripId));
    }

    @Operation(summary = "예상 세액 조회 API (X2)", description = "신고 상황별 예상 세액과 계산 근거(공제, 세율, 환율, 정책 출처)")
    @GetMapping("/tax-estimate")
    public ApiResponse<TaxEstimateResponse> getTaxEstimate(
        @AuthenticationPrincipal AuthMember authMember,
        @Parameter(description = "여행 id") @PathVariable("tripId") Long tripId
    ) {
        return ApiResponse.success(taxService.getTaxEstimate(authMember.memberId(), tripId));
    }

    @Operation(summary = "수취자별 세액 분배 조회 API (X3)",
        description = "수취자별 품목 합계, 분담 세액, 청구 금액과 복사용 청구 내역")
    @GetMapping("/tax-split")
    public ApiResponse<TaxSplitResponse> getTaxSplit(
        @AuthenticationPrincipal AuthMember authMember,
        @Parameter(description = "여행 id") @PathVariable("tripId") Long tripId
    ) {
        return ApiResponse.success(taxService.getTaxSplit(authMember.memberId(), tripId));
    }
}
