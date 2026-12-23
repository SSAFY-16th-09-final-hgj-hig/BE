package com.segwanbiseo.server.domain.policy.repository;

import com.segwanbiseo.server.domain.policy.entity.CustomsJurisdiction;
import com.segwanbiseo.server.domain.policy.entity.PolicyVersion;
import com.segwanbiseo.server.domain.policy.entity.VerificationStatus;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PolicyVersionRepository extends JpaRepository<PolicyVersion, Long> {

    /**
     * 관할의 기준일에 시행 중인 특정 상태의 버전. 시행 시작일이 늦은 버전(같으면 버전 번호가 큰 버전)이 앞에 온다.
     */
    @Query("""
        select v from PolicyVersion v
        join fetch v.jurisdiction j
        where j.code = :code
          and v.status = :status
          and v.effectiveFrom <= :date
          and (v.effectiveTo is null or v.effectiveTo >= :date)
        order by v.effectiveFrom desc, v.versionNo desc
        """)
    List<PolicyVersion> findEffective(@Param("code") String jurisdictionCode,
                                      @Param("status") VerificationStatus status,
                                      @Param("date") LocalDate date);

    boolean existsBySeedKey(String seedKey);

    @Query("select coalesce(max(v.versionNo), 0) from PolicyVersion v where v.jurisdiction = :jurisdiction")
    int findMaxVersionNo(@Param("jurisdiction") CustomsJurisdiction jurisdiction);
}
