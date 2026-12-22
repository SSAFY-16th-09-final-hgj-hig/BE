package com.segwanbiseo.server.domain.regulation.entity;

import com.segwanbiseo.server.global.common.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * RAG 에 사용하는 규정 원본 문서.
 * 문서를 쪼갠 청크와 임베딩은 벡터 스토어(PGVector)에 저장하고, metadata 의 document_id 로 연결한다.
 */
@Getter
@Entity
@Table(name = "regulation_document")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RegulationDocument extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "document_id")
    private Long id;

    @Column(nullable = false)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private RegulationCategory category;

    // 국가별 규정일 때만 (ISO 국가 코드)
    @Column(length = 2)
    private String countryCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(10)")
    private SourceType sourceType;

    // 원본 파일 (TEXT 직접 입력은 NULL)
    private String s3Key;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private IndexStatus indexStatus;

    @Column(nullable = false)
    private int chunkCount;

    @Builder
    private RegulationDocument(String title, RegulationCategory category, String countryCode,
                               SourceType sourceType, String s3Key) {
        this.title = title;
        this.category = category;
        this.countryCode = countryCode;
        this.sourceType = sourceType;
        this.s3Key = s3Key;
        this.indexStatus = IndexStatus.INDEXING;
        this.chunkCount = 0;
    }

    /**
     * 정제 문서가 바뀌어 다시 색인할 때 분류 정보를 맞추고 상태를 INDEXING 으로 되돌린다.
     */
    public void restartIndexing(RegulationCategory category, String countryCode) {
        this.category = category;
        this.countryCode = countryCode;
        this.indexStatus = IndexStatus.INDEXING;
    }

    public void completeIndexing(int chunkCount) {
        this.indexStatus = IndexStatus.INDEXED;
        this.chunkCount = chunkCount;
    }

    public void failIndexing() {
        this.indexStatus = IndexStatus.FAILED;
    }
}
