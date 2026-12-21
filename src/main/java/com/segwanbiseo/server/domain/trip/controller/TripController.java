package com.segwanbiseo.server.domain.trip.controller;

import com.segwanbiseo.server.domain.trip.dto.request.TripCreateRequest;
import com.segwanbiseo.server.domain.trip.dto.request.TripStatusFilter;
import com.segwanbiseo.server.domain.trip.dto.request.TripUpdateRequest;
import com.segwanbiseo.server.domain.trip.dto.response.TripDetailResponse;
import com.segwanbiseo.server.domain.trip.dto.response.TripIdResponse;
import com.segwanbiseo.server.domain.trip.dto.response.TripSummaryResponse;
import com.segwanbiseo.server.domain.trip.service.TripService;
import com.segwanbiseo.server.global.common.response.ApiResponse;
import com.segwanbiseo.server.global.common.response.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * TODO(#10): Security 머지 후 X-Member-Id 헤더를 @AuthenticationPrincipal 로 교체
 */
@Tag(name = "여행 원장 API", description = "여행 원장 생성·조회·수정·삭제 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/trips")
public class TripController {

    private static final String MEMBER_ID_HEADER = "X-Member-Id";

    private final TripService tripService;

    @Operation(summary = "여행 생성 API")
    @PostMapping
    public ApiResponse<TripIdResponse> createTrip(
        @Parameter(description = "로그인 회원 id (인증 적용 전 임시)") @RequestHeader(MEMBER_ID_HEADER) Long memberId,
        @Parameter(description = "여행 생성 요청 json") @Valid @RequestBody TripCreateRequest request
    ) {
        return ApiResponse.success(tripService.createTrip(memberId, request));
    }

    @Operation(summary = "내 여행 목록 조회 API")
    @GetMapping
    @Parameters(value = {
        @Parameter(name = "status", description = "상태 필터(ALL: 전체, ONGOING: 진행 중, PAST: 지난 여행)"),
        @Parameter(name = "page", description = "페이지 번호(0부터 시작)"),
        @Parameter(name = "size", description = "한 페이지 당 여행 개수(1~100)"),
    })
    public ApiResponse<PageResponse<TripSummaryResponse>> getTrips(
        @Parameter(description = "로그인 회원 id (인증 적용 전 임시)") @RequestHeader(MEMBER_ID_HEADER) Long memberId,
        @RequestParam(name = "status", defaultValue = "ALL") TripStatusFilter status,
        @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
        @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return ApiResponse.success(tripService.getTrips(memberId, status, page, size));
    }

    @Operation(summary = "여행 상세 조회 API")
    @GetMapping("/{tripId}")
    public ApiResponse<TripDetailResponse> getTrip(
        @Parameter(description = "로그인 회원 id (인증 적용 전 임시)") @RequestHeader(MEMBER_ID_HEADER) Long memberId,
        @Parameter(description = "조회할 여행 id") @PathVariable("tripId") Long tripId
    ) {
        return ApiResponse.success(tripService.getTrip(memberId, tripId));
    }

    @Operation(summary = "여행 수정 API")
    @PutMapping("/{tripId}")
    public ApiResponse<TripIdResponse> updateTrip(
        @Parameter(description = "로그인 회원 id (인증 적용 전 임시)") @RequestHeader(MEMBER_ID_HEADER) Long memberId,
        @Parameter(description = "수정할 여행 id") @PathVariable("tripId") Long tripId,
        @Parameter(description = "여행 수정 요청 json") @Valid @RequestBody TripUpdateRequest request
    ) {
        return ApiResponse.success(tripService.updateTrip(memberId, tripId, request));
    }

    @Operation(summary = "여행 삭제 API")
    @DeleteMapping("/{tripId}")
    public ApiResponse<Void> deleteTrip(
        @Parameter(description = "로그인 회원 id (인증 적용 전 임시)") @RequestHeader(MEMBER_ID_HEADER) Long memberId,
        @Parameter(description = "삭제할 여행 id") @PathVariable("tripId") Long tripId
    ) {
        tripService.deleteTrip(memberId, tripId);
        return ApiResponse.success();
    }
}
