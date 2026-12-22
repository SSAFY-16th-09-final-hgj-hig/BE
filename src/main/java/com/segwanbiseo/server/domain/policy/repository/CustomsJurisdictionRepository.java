package com.segwanbiseo.server.domain.policy.repository;

import com.segwanbiseo.server.domain.policy.entity.CustomsJurisdiction;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomsJurisdictionRepository extends JpaRepository<CustomsJurisdiction, Long> {

    Optional<CustomsJurisdiction> findByCode(String code);
}
