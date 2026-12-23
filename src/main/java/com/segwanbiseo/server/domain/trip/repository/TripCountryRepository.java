package com.segwanbiseo.server.domain.trip.repository;

import com.segwanbiseo.server.domain.trip.entity.TripCountry;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TripCountryRepository extends JpaRepository<TripCountry, Long> {

    List<TripCountry> findAllByTripIdOrderByIdAsc(Long tripId);

    // 여행 목록 한 페이지의 방문 국가를 한 번에 조회 (여행마다 따로 조회하지 않도록)
    List<TripCountry> findAllByTripIdInOrderByIdAsc(Collection<Long> tripIds);

    // 한 번의 DELETE 로 지운다 (파생 delete 는 먼저 조회한 뒤 행마다 DELETE 를 보낸다)
    @Modifying(flushAutomatically = true)
    @Query("delete from TripCountry c where c.trip.id = :tripId")
    int deleteAllByTripId(@Param("tripId") Long tripId);
}
