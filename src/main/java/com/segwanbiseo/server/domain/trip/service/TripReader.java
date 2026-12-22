package com.segwanbiseo.server.domain.trip.service;

import com.segwanbiseo.server.domain.trip.entity.Trip;
import com.segwanbiseo.server.domain.trip.exception.TripErrorCode;
import com.segwanbiseo.server.domain.trip.repository.TripRepository;
import com.segwanbiseo.server.global.exception.GeneralException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 여행 조회 + 소유권 검증 공통 컴포넌트 (여행, 품목, 영수증, 세액 등 여러 도메인에서 사용)
 */
@Component
@RequiredArgsConstructor
public class TripReader {

    private final TripRepository tripRepository;

    /**
     * 내 여행만 조회한다. 없거나, 삭제됐거나, 다른 회원의 여행이면 존재 여부를 숨기기 위해 모두 404.
     */
    public Trip getMyTrip(Long memberId, Long tripId) {
        return tripRepository.findByIdAndMemberIdAndDeletedAtIsNull(tripId, memberId)
            .orElseThrow(() -> new GeneralException(TripErrorCode.TRIP_NOT_FOUND));
    }
}
