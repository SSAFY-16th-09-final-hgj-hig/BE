package com.segwanbiseo.server.domain.policy.repository;

import com.segwanbiseo.server.domain.policy.entity.PolicyAuditLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PolicyAuditLogRepository extends JpaRepository<PolicyAuditLog, Long> {

    List<PolicyAuditLog> findAllByPolicyVersionIdOrderByIdAsc(Long policyVersionId);
}
