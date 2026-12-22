package com.segwanbiseo.server.domain.policy.entity.source;

import com.segwanbiseo.server.domain.policy.entity.PolicyVersion;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 정책 버전의 근거 출처. 한 버전에 공식 원문과 외부 데이터셋 등 여러 출처가 붙을 수 있다.
 */
@Getter
@Entity
@Table(name = "policy_source")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PolicySource {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "policy_source_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "policy_version_id", nullable = false)
    private PolicyVersion policyVersion;

    @Column(nullable = false)
    private int sortOrder;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private SourceType sourceType;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 1000)
    private String url;

    // 근거 조문 (예: 제19조, 별표 11)
    @Column(length = 200)
    private String citation;

    // 제공처가 밝힌 확인·갱신일 (외부 데이터셋의 "verified" 표시는 여기에만 기록하고 우리 상태로 바꾸지 않는다)
    private LocalDate providerCheckedOn;

    // 우리 서비스 검토자가 원문과 대조한 날 (버전 승인 시 공식 출처에 기록)
    private LocalDate verifiedOn;

    @Column(nullable = false)
    private LocalDateTime collectedAt;

    @Column(length = 64)
    private String contentHash;

    // 라이선스 (예: CC BY 4.0, 공공누리 1유형)
    @Column(length = 100)
    private String license;

    // 저작자 표시 문구
    @Column(length = 300)
    private String attribution;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "raw_source_snapshot_id")
    private RawSourceSnapshot rawSnapshot;

    @Builder
    private PolicySource(PolicyVersion policyVersion, SourceType sourceType, String title, String url,
                         String citation, LocalDate providerCheckedOn, LocalDateTime collectedAt, String license,
                         String attribution, RawSourceSnapshot rawSnapshot) {
        this.policyVersion = policyVersion;
        this.sourceType = sourceType;
        this.title = title;
        this.url = url;
        this.citation = citation;
        this.providerCheckedOn = providerCheckedOn;
        this.collectedAt = collectedAt;
        this.license = license;
        this.attribution = attribution;
        this.rawSnapshot = rawSnapshot;
        this.contentHash = rawSnapshot == null ? null : rawSnapshot.getContentHash();
    }

    public boolean isOfficial() {
        return sourceType.isOfficial();
    }

    public void assignSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    /**
     * 버전 승인 시 호출된다
     */
    public void markVerified(LocalDate date) {
        this.verifiedOn = date;
    }
}
