package com.segwanbiseo.server.domain.regulation.repository;

import static com.segwanbiseo.server.global.config.rag.RagConfig.PGVECTOR_JDBC_TEMPLATE;
import static com.segwanbiseo.server.global.config.rag.RagConfig.VECTOR_TABLE;

import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 적재 관리용 청크 조회·삭제. 유사도 검색과 저장은 Spring AI VectorStore 가 담당한다.
 */
@Repository
@ConditionalOnProperty(prefix = "rag", name = "enabled", havingValue = "true")
public class RegulationChunkRepository {

    private final JdbcTemplate jdbcTemplate;

    public RegulationChunkRepository(@Qualifier(PGVECTOR_JDBC_TEMPLATE) JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 이 문서의 청크가 모두 같은 내용(해시)으로 저장되어 있는지 확인한다.
     */
    public boolean isUpToDate(String sourceKey, Long documentId, String contentHash, int chunkCount) {
        Integer total = jdbcTemplate.queryForObject(
            "SELECT count(*) FROM " + VECTOR_TABLE + " WHERE metadata->>'source_key' = ?", Integer.class, sourceKey
        );
        Integer matched = jdbcTemplate.queryForObject(
            "SELECT count(*) FROM " + VECTOR_TABLE + " WHERE metadata->>'source_key' = ?"
                + " AND metadata->>'content_hash' = ? AND metadata->>'document_id' = ?",
            Integer.class, sourceKey, contentHash, String.valueOf(documentId)
        );
        return total != null && total.equals(matched) && total == chunkCount;
    }

    /**
     * 새 청크를 저장한 뒤 같은 문서의 이전 청크를 지운다.
     */
    public void deleteOutdated(String sourceKey, String contentHash) {
        jdbcTemplate.update(
            "DELETE FROM " + VECTOR_TABLE + " WHERE metadata->>'source_key' = ? AND metadata->>'content_hash' <> ?",
            sourceKey, contentHash
        );
    }

    public List<StoredSource> findStoredSources() {
        return jdbcTemplate.query(
            "SELECT DISTINCT metadata->>'source_key' AS source_key, (metadata->>'document_id')::bigint AS document_id"
                + " FROM " + VECTOR_TABLE + " WHERE metadata->>'source_key' IS NOT NULL",
            (rs, rowNum) -> new StoredSource(rs.getString("source_key"), rs.getLong("document_id"))
        );
    }

    public void deleteBySourceKey(String sourceKey) {
        jdbcTemplate.update("DELETE FROM " + VECTOR_TABLE + " WHERE metadata->>'source_key' = ?", sourceKey);
    }

    public record StoredSource(String sourceKey, Long documentId) {
    }
}
