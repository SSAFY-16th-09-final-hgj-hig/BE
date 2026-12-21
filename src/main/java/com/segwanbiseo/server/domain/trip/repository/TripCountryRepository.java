package com.segwanbiseo.server.domain.trip.repository;

import com.segwanbiseo.server.domain.trip.entity.TripCountry;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TripCountryRepository extends JpaRepository<TripCountry, Long> {

    List<TripCountry> findAllByTripIdOrderByIdAsc(Long tripId);

    void deleteAllByTripId(Long tripId);
}
