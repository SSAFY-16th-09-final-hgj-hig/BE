package com.segwanbiseo.server.domain.policy.repository;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.policy.entity.CustomsJurisdiction;
import com.segwanbiseo.server.domain.policy.entity.JurisdictionCoverage;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JurisdictionCoverageRepository extends JpaRepository<JurisdictionCoverage, Long> {

    Optional<JurisdictionCoverage> findByJurisdictionAndCategory(CustomsJurisdiction jurisdiction,
                                                                 ItemCategory category);

    List<JurisdictionCoverage> findAllByJurisdiction(CustomsJurisdiction jurisdiction);
}
