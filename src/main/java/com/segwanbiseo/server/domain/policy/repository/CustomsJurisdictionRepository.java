package com.segwanbiseo.server.domain.policy.repository;

import com.segwanbiseo.server.domain.policy.entity.CustomsJurisdiction;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomsJurisdictionRepository extends JpaRepository<CustomsJurisdiction, Long> {

    Optional<CustomsJurisdiction> findByCode(String code);

    /**
     * 정책 버전의 관할을 잠근다. 같은 관할의 승인·반려를 한 번에 하나씩만 처리하게 한다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select j from CustomsJurisdiction j
        where j.id = (select v.jurisdiction.id from PolicyVersion v where v.id = :versionId)
        """)
    Optional<CustomsJurisdiction> findByVersionIdForUpdate(@Param("versionId") Long versionId);
}
