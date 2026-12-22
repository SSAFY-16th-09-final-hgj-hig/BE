package com.segwanbiseo.server.domain.policy.entity.source;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 수집한 외부 원본의 메타데이터. 내용 자체는 RawSourceStorage 에 있고 여기에는 저장 키만 둔다.
 */
@Getter
@Entity
@Table(
    name = "raw_source_snapshot",
    indexes = @Index(name = "idx_raw_snapshot_url_hash", columnList = "url, content_hash")
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RawSourceSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "raw_source_snapshot_id")
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private SourceType sourceType;

    @Column(nullable = false, length = 1000)
    private String url;

    // 예: text/csv, application/json, text/html
    @Column(nullable = false, length = 100)
    private String contentType;

    // SHA-256 (hex). 같은 내용이 다시 수집됐는지, 원본이 바뀌었는지 판단한다
    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    @Column(nullable = false)
    private long sizeBytes;

    @Column(nullable = false, unique = true, length = 100)
    private String storageKey;

    @Column(nullable = false)
    private LocalDateTime fetchedAt;

    @Builder
    private RawSourceSnapshot(SourceType sourceType, String url, String contentType, String contentHash,
                              long sizeBytes, String storageKey, LocalDateTime fetchedAt) {
        this.sourceType = sourceType;
        this.url = url;
        this.contentType = contentType;
        this.contentHash = contentHash;
        this.sizeBytes = sizeBytes;
        this.storageKey = storageKey;
        this.fetchedAt = fetchedAt;
    }
}
