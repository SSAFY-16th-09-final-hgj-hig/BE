package com.segwanbiseo.server.domain.regulation.ingestion;

/**
 * 검색 단위로 자른 규정 조각
 *
 * @param section 조각이 속한 소제목
 * @param content 문서 제목·소제목을 앞에 붙인 본문. 조각만 따로 읽어도 어떤 규정인지 알 수 있다.
 */
public record RegulationChunk(String section, String content) {
}
