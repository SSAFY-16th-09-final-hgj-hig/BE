package com.segwanbiseo.server.domain.trip.repository;

import com.segwanbiseo.server.domain.trip.entity.Trip;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TripRepository extends JpaRepository<Trip, Long> {

    // 소유권 검증: 본인 여행이 아니면 조회되지 않는다 (IDOR 차단)
    Optional<Trip> findByIdAndMemberIdAndDeletedAtIsNull(Long id, Long memberId);

    Page<Trip> findAllByMemberIdAndDeletedAtIsNull(Long memberId, Pageable pageable);

    // 진행 중: 귀국일이 기준일 이후(당일 포함)
    Page<Trip> findAllByMemberIdAndDeletedAtIsNullAndReturnDateGreaterThanEqual(
        Long memberId, LocalDate date, Pageable pageable);

    // 지난 여행: 귀국일이 기준일 이전
    Page<Trip> findAllByMemberIdAndDeletedAtIsNullAndReturnDateLessThan(
        Long memberId, LocalDate date, Pageable pageable);
}
