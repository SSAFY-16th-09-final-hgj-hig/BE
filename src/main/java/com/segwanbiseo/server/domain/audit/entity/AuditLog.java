package com.segwanbiseo.server.domain.audit.entity;

import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.global.common.entity.BaseCreatedTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "audit_log")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuditLog extends BaseCreatedTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "log_id")
    private Long id;

    // 비로그인 상태에서 실패한 경우 NULL
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private Member member;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private AuditAction action;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)")
    private AuditTargetType targetType;

    private Long targetId;

    @Column(length = 45) // IPv6 최대 길이
    private String clientIp;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(10)")
    private AuditResult result;

    // 개인정보는 마스킹한 요약만 저장
    private String detail;

    @Builder
    private AuditLog(Member member, AuditAction action, AuditTargetType targetType, Long targetId,
                     String clientIp, AuditResult result, String detail) {
        this.member = member;
        this.action = action;
        this.targetType = targetType;
        this.targetId = targetId;
        this.clientIp = clientIp;
        this.result = result;
        this.detail = detail;
    }
}
