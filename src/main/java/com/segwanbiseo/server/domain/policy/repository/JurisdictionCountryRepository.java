package com.segwanbiseo.server.domain.policy.repository;

import com.segwanbiseo.server.domain.policy.entity.CustomsJurisdiction;
import com.segwanbiseo.server.domain.policy.entity.JurisdictionCountry;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JurisdictionCountryRepository extends JpaRepository<JurisdictionCountry, Long> {

    @EntityGraph(attributePaths = "jurisdiction")
    Optional<JurisdictionCountry> findByCountryCode(String countryCode);

    List<JurisdictionCountry> findAllByJurisdiction(CustomsJurisdiction jurisdiction);
}
