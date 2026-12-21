package com.segwanbiseo.server.domain.trip.service;

import com.segwanbiseo.server.domain.trip.dto.request.TripCreateRequest;
import com.segwanbiseo.server.domain.trip.dto.request.TripStatusFilter;
import com.segwanbiseo.server.domain.trip.dto.request.TripUpdateRequest;
import com.segwanbiseo.server.domain.trip.dto.response.TripDetailResponse;
import com.segwanbiseo.server.domain.trip.dto.response.TripIdResponse;
import com.segwanbiseo.server.domain.trip.dto.response.TripSummaryResponse;
import com.segwanbiseo.server.global.common.response.PageResponse;

/**
 * 모든 메서드는 로그인 회원 ID 를 받아 본인 여행만 다룬다.
 */
public interface TripService {

    TripIdResponse createTrip(Long memberId, TripCreateRequest request);

    PageResponse<TripSummaryResponse> getTrips(Long memberId, TripStatusFilter status, int page, int size);

    TripDetailResponse getTrip(Long memberId, Long tripId);

    TripIdResponse updateTrip(Long memberId, Long tripId, TripUpdateRequest request);

    void deleteTrip(Long memberId, Long tripId);
}
