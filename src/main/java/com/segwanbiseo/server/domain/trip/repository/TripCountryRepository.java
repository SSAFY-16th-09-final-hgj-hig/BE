package com.segwanbiseo.server.domain.trip.repository;

import com.segwanbiseo.server.domain.trip.entity.TripCountry;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TripCountryRepository extends JpaRepository<TripCountry, Long> {

    List<TripCountry> findAllByTripIdOrderByIdAsc(Long tripId);

    // 여행 목록 한 페이지의 방문 국가를 한 번에 조회 (여행마다 따로 조회하지 않도록)
    List<TripCountry> findAllByTripIdInOrderByIdAsc(Collection<Long> tripIds);

    void deleteAllByTripId(Long tripId);
}
