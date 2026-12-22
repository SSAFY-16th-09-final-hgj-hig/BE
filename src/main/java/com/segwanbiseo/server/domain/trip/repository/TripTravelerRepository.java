package com.segwanbiseo.server.domain.trip.repository;

import com.segwanbiseo.server.domain.trip.entity.TripTraveler;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TripTravelerRepository extends JpaRepository<TripTraveler, Long> {

    Optional<TripTraveler> findByTripId(Long tripId);
}
