package com.segwanbiseo.server.domain.member.entity;

import com.segwanbiseo.server.global.common.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(
    name = "member",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_member_provider",
        columnNames = {"auth_provider", "provider_user_id"}
    )
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member extends BaseTimeEntity {

    private static final int WITHDRAWAL_GRACE_DAYS = 30;  // 탈퇴 유예 기간 (철회 가능)

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_id")
    private Long id;

    // 소셜 로그인은 이메일 동의를 안 할 수 있어 NULL 허용
    @Column(unique = true)
    private String email;

    // LOCAL 로그인만 사용 (소셜은 NULL)
    private String passwordHash;

    @Column(nullable = false, length = 12)
    private String nickname;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private AuthProvider authProvider;

    // 소셜 서비스의 고유 ID (LOCAL 은 NULL)
    private String providerUserId;

    // 거주국 (ISO 국가 코드, 선택)
    @Column(length = 2)
    private String residenceCountry;

    // 선호 통화 (ISO 통화 코드, 선택)
    @Column(length = 3)
    private String preferredCurrency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private MemberStatus status;

    // 탈퇴 요청 시각
    private LocalDateTime withdrawnAt;

    @Builder
    private Member(String email, String passwordHash, String nickname, AuthProvider authProvider,
                   String providerUserId, String residenceCountry, String preferredCurrency) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.nickname = nickname;
        this.authProvider = authProvider;
        this.providerUserId = providerUserId;
        this.residenceCountry = residenceCountry;
        this.preferredCurrency = preferredCurrency;
        this.role = Role.ROLE_USER;
        this.status = MemberStatus.ACTIVE;
    }

    public void updateProfile(String nickname, String residenceCountry, String preferredCurrency) {
        if (nickname != null) {
            this.nickname = nickname;
        }
        if (residenceCountry != null) {
            this.residenceCountry = residenceCountry;
        }
        if (preferredCurrency != null) {
            this.preferredCurrency = preferredCurrency;
        }
    }

    public void changePassword(String passwordHash) {  // 평문이 아닌 해시만 받음
        this.passwordHash = passwordHash;
    }

    public void withdraw() {
        this.status = MemberStatus.WITHDRAWN;
        this.withdrawnAt = LocalDateTime.now();
    }

    public void cancelWithdrawal() {
        this.status = MemberStatus.ACTIVE;
        this.withdrawnAt = null;
    }

    public boolean isWithdrawn() {
        return status == MemberStatus.WITHDRAWN;
    }

    public boolean isWithdrawalCancelable(LocalDateTime now) {  // 탈퇴 유예 기간 내에 가능
        return isWithdrawn() && !now.isAfter(withdrawnAt.plusDays(WITHDRAWAL_GRACE_DAYS));
    }
}
