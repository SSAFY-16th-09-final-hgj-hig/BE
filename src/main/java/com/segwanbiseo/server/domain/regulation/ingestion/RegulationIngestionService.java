package com.segwanbiseo.server.domain.regulation.ingestion;

import com.segwanbiseo.server.domain.regulation.entity.IndexStatus;
import com.segwanbiseo.server.domain.regulation.entity.RegulationDocument;
import com.segwanbiseo.server.domain.regulation.entity.SourceType;
import com.segwanbiseo.server.domain.regulation.repository.RegulationChunkRepository;
import com.segwanbiseo.server.domain.regulation.repository.RegulationChunkRepository.StoredSource;
import com.segwanbiseo.server.domain.regulation.repository.RegulationDocumentRepository;
import com.segwanbiseo.server.global.config.rag.RagProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * 정제 문서를 청크로 나눠 임베딩하고 PGVector 에 저장한다. 내용이 그대로인 문서는 건너뛰어 임베딩 비용을 아낀다.
 *
 * <p>MySQL 과 PGVector 는 하나의 트랜잭션으로 묶을 수 없고, 임베딩 API 호출 동안 DB 트랜잭션을 잡고 있지 않도록
 * 메서드 전체에 @Transactional 을 붙이지 않는다. 대신 새 청크 저장 → 이전 청크 삭제 순서로 처리해
 * 중간에 실패해도 기존 청크로 검색이 계속되고, 다음 실행에서 다시 맞춰진다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "rag", name = "enabled", havingValue = "true")
public class RegulationIngestionService {

    private final RegulationSourceLoader sourceLoader;
    private final RegulationChunker chunker;
    private final RegulationDocumentRepository documentRepository;
    private final RegulationChunkRepository chunkRepository;
    private final VectorStore vectorStore;
    private final RagProperties properties;

    public IngestionResult ingestAll() {
        return ingest(sourceLoader.load(properties.ingestion().location()));
    }

    IngestionResult ingest(List<RegulationSource> sources) {
        // 경로 설정 실수로 문서를 하나도 못 찾았을 때 저장된 규정을 전부 지우지 않도록 막는다.
        if (sources.isEmpty()) {
            throw new IllegalStateException("적재할 규정 문서가 없습니다: " + properties.ingestion().location());
        }

        int indexed = 0;
        int skipped = 0;
        int failed = 0;

        for (RegulationSource source : sources) {
            try {
                if (index(source)) {
                    indexed++;
                } else {
                    skipped++;
                }
            } catch (RuntimeException exception) {
                failed++;
                log.error("규정 문서 색인 실패: {}", source.sourceKey(), exception);
            }
        }
        int removed = removeDeletedSources(sources);

        IngestionResult result = new IngestionResult(indexed, skipped, removed, failed);
        log.info("규정 문서 적재 완료: {}", result);
        return result;
    }

    private boolean index(RegulationSource source) {
        RagProperties.Ingestion ingestion = properties.ingestion();
        List<RegulationChunk> chunks =
            chunker.chunk(source.title(), source.body(), ingestion.maxTokens(), ingestion.overlapTokens());
        String contentHash = hash(source, chunks);

        RegulationDocument document = documentRepository.findFirstByTitleOrderByIdAsc(source.title()).orElse(null);

        if (document != null && document.getIndexStatus() == IndexStatus.INDEXED
            && chunkRepository.isUpToDate(source.sourceKey(), document.getId(), contentHash, chunks.size())) {
            return false;
        }

        if (document == null) {
            document = RegulationDocument.builder()
                .title(source.title())
                .category(source.category())
                .countryCode(source.countryCode())
                .sourceType(SourceType.TEXT)
                .build();
        } else {
            document.restartIndexing(source.category(), source.countryCode());
        }
        document = documentRepository.save(document);

        try {
            vectorStore.add(toVectorDocuments(source, document.getId(), chunks, contentHash));
            chunkRepository.deleteOutdated(source.sourceKey(), contentHash);
        } catch (RuntimeException exception) {
            document.failIndexing();
            documentRepository.save(document);
            throw exception;
        }

        document.completeIndexing(chunks.size());
        documentRepository.save(document);
        return true;
    }

    // 레포지토리에서 지운 문서는 검색에서도 사라져야 한다. source_key 가 없는 청크(관리자 등록 문서)는 건드리지 않는다.
    private int removeDeletedSources(List<RegulationSource> sources) {
        Set<String> currentKeys = sources.stream().map(RegulationSource::sourceKey).collect(Collectors.toSet());
        Set<String> currentTitles = sources.stream().map(RegulationSource::title).collect(Collectors.toSet());
        int removed = 0;

        for (StoredSource stored : chunkRepository.findStoredSources()) {
            if (currentKeys.contains(stored.sourceKey())) {
                continue;
            }
            chunkRepository.deleteBySourceKey(stored.sourceKey());
            // 파일 이름만 바뀐 문서는 제목이 같은 행을 계속 쓰므로 지우지 않는다.
            documentRepository.findById(stored.documentId())
                .filter(document -> !currentTitles.contains(document.getTitle()))
                .ifPresent(documentRepository::delete);
            removed++;
        }
        return removed;
    }

    private List<Document> toVectorDocuments(RegulationSource source, Long documentId, List<RegulationChunk> chunks,
                                             String contentHash) {
        List<Document> documents = new ArrayList<>();

        for (int i = 0; i < chunks.size(); i++) {
            RegulationChunk chunk = chunks.get(i);
            // 같은 내용은 항상 같은 id 가 되어, 중간에 실패하고 다시 실행해도 중복 저장되지 않는다.
            String id = UUID.nameUUIDFromBytes(
                (source.sourceKey() + ":" + contentHash + ":" + i).getBytes(StandardCharsets.UTF_8)
            ).toString();
            documents.add(new Document(id, chunk.content(), metadata(source, documentId, chunk, contentHash)));
        }
        return documents;
    }

    private Map<String, Object> metadata(RegulationSource source, Long documentId, RegulationChunk chunk,
                                         String contentHash) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put(RegulationMetadata.DOCUMENT_ID, documentId);
        metadata.put(RegulationMetadata.TITLE, source.title());
        metadata.put(RegulationMetadata.SECTION, chunk.section());
        metadata.put(RegulationMetadata.CATEGORY, source.category().name());
        metadata.put(RegulationMetadata.COUNTRY_CODE, source.countryCode());
        metadata.put(RegulationMetadata.DIRECTION, source.direction().name());
        metadata.put(RegulationMetadata.ITEM_CATEGORIES, source.itemCategories().stream().map(Enum::name).toList());
        metadata.put(RegulationMetadata.SOURCE_TYPE, SourceType.TEXT.name());
        metadata.put(RegulationMetadata.SOURCE_TIER, source.sourceTier().name());
        metadata.put(RegulationMetadata.VERIFICATION_STATUS, source.verificationStatus().name());
        metadata.put(RegulationMetadata.LANGUAGE, source.language());
        metadata.put(RegulationMetadata.SOURCE_URL, source.sourceUrl());
        metadata.put(RegulationMetadata.CHECKED_DATE, source.checkedDate().toString());
        metadata.put(RegulationMetadata.EFFECTIVE_DAY,
            source.effectiveFrom() == null ? 0 : source.effectiveFrom().toEpochDay());
        metadata.put(RegulationMetadata.SOURCE_KEY, source.sourceKey());
        metadata.put(RegulationMetadata.CONTENT_HASH, contentHash);
        if (source.effectiveFrom() != null) {
            metadata.put(RegulationMetadata.EFFECTIVE_FROM, source.effectiveFrom().toString());
        }
        return metadata;
    }

    // 본문·메타데이터뿐 아니라 임베딩 모델이나 청크 크기가 바뀌어도 다시 색인되도록 함께 해시한다.
    private String hash(RegulationSource source, List<RegulationChunk> chunks) {
        RagProperties.Embedding embedding = properties.embedding();
        String content = String.join("\n", source.toString(), chunks.toString(), embedding.model(),
            String.valueOf(embedding.dimensions()));

        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(content.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
