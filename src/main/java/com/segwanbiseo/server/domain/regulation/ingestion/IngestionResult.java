package com.segwanbiseo.server.domain.regulation.ingestion;

/**
 * 적재 결과 (문서 수 기준)
 */
public record IngestionResult(int indexed, int skipped, int removed, int failed) {
}
