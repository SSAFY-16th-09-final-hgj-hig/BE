package com.segwanbiseo.server.domain.policy.entity;

import com.segwanbiseo.server.global.common.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 관리자 작업 기록. 추가만 하고 고치거나 지우지 않는다.
 */
@Getter
@Entity
@Table(
    name = "policy_audit_log",
    indexes = @Index(name = "idx_policy_audit_version", columnList = "policy_version_id")
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PolicyAuditLog extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "policy_audit_log_id")
    private Long id;

    @Column(name = "policy_version_id", nullable = false)
    private Long policyVersionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private PolicyAuditAction action;

    // 작업한 관리자 회원 ID
    @Column(nullable = false)
    private Long adminId;

    // 바뀐 내용이나 사유
    @Column(length = 1200)
    private String detail;

    @Builder
    private PolicyAuditLog(Long policyVersionId, PolicyAuditAction action, Long adminId, String detail) {
        this.policyVersionId = policyVersionId;
        this.action = action;
        this.adminId = adminId;
        this.detail = detail;
    }
}
