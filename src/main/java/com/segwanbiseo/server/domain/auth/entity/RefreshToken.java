package com.segwanbiseo.server.domain.auth.entity;

import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.global.common.entity.BaseCreatedTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "refresh_token")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefreshToken extends BaseCreatedTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "token_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    // 원문 토큰은 저장하지 않고 해시만 저장
    @Column(nullable = false, unique = true)
    private String tokenHash;

    // 기기 식별 정보
    private String deviceInfo;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    // 폐기 여부
    @Column(nullable = false)
    private boolean revoked;

    @Builder
    private RefreshToken(Member member, String tokenHash, String deviceInfo, LocalDateTime expiresAt) {
        this.member = member;
        this.tokenHash = tokenHash;
        this.deviceInfo = deviceInfo;
        this.expiresAt = expiresAt;
        this.revoked = false;
    }

    public void revoke() {
        this.revoked = true;
    }

    public boolean isExpired() {
        return expiresAt.isBefore(LocalDateTime.now());
    }
}
