package com.segwanbiseo.server.domain.trip.controller;

import com.segwanbiseo.server.domain.trip.dto.request.TripTravelerRequest;
import com.segwanbiseo.server.domain.trip.dto.response.TripTravelerResponse;
import com.segwanbiseo.server.domain.trip.service.TripTravelerService;
import com.segwanbiseo.server.global.common.response.ApiResponse;
import com.segwanbiseo.server.global.security.AuthMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "여행자 조건 API",
    description = "물품을 휴대해 입국하는 여행자의 조건. 면세 한도는 여행자 기준, 세액 분배는 품목의 수취자 기준이다")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/trips/{tripId}/traveler")
public class TripTravelerController {

    private final TripTravelerService travelerService;

    @Operation(summary = "여행자 조건 조회 API", description = "아직 저장하지 않았으면 configured=false 와 기본값을 돌려준다")
    @GetMapping
    public ApiResponse<TripTravelerResponse> getTraveler(
        @AuthenticationPrincipal AuthMember authMember,
        @Parameter(description = "여행 id") @PathVariable("tripId") Long tripId
    ) {
        return ApiResponse.success(travelerService.getTraveler(authMember.memberId(), tripId));
    }

    @Operation(summary = "여행자 조건 저장 API", description = "처음이면 생성, 있으면 전체 교체 (생략한 값은 비워진다)")
    @PutMapping
    public ApiResponse<TripTravelerResponse> saveTraveler(
        @AuthenticationPrincipal AuthMember authMember,
        @Parameter(description = "여행 id") @PathVariable("tripId") Long tripId,
        @Parameter(description = "여행자 조건 json") @Valid @RequestBody TripTravelerRequest request
    ) {
        return ApiResponse.success(travelerService.saveTraveler(authMember.memberId(), tripId, request));
    }
}
