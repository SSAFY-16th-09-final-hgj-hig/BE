package com.segwanbiseo.server.global.config.rag;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * RAG(규정 검색) 설정.
 * RAG 를 켠 환경에서만 필수 값을 검사해, 키가 없는 팀원 PC 와 테스트에서도 서버가 뜨게 한다.
 */
@ConfigurationProperties(prefix = "rag")
public record RagProperties(
    boolean enabled,
    PgVector pgvector,
    Embedding embedding,
    Ingestion ingestion,
    Search search
) {

    public RagProperties {
        if (enabled) {
            require(pgvector.url(), "rag.pgvector.url");
            require(pgvector.username(), "PGVECTOR_USERNAME");
            require(pgvector.password(), "PGVECTOR_PASSWORD");
            require(embedding.gmsUrl(), "GMS_BASE_URL");
            require(embedding.apiKey(), "GMS_API_KEY");
        }
    }

    private static void require(String value, String name) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalStateException("RAG_ENABLED=true 이면 " + name + " 값이 필요합니다.");
        }
    }

    public record PgVector(String url, String username, String password) {

        @Override
        public String toString() {  // 비밀번호가 로그에 남지 않도록 제외
            return "PgVector[url=" + url + ", username=" + username + "]";
        }
    }

    public record Embedding(EmbeddingProvider provider, String gmsUrl, String apiKey, int dimensions, Duration timeout) {

        public String baseUrl() {
            return gmsUrl + provider.getPath();
        }

        public String model() {
            return provider.getModel();
        }

        @Override
        public String toString() {  // API 키가 로그에 남지 않도록 제외
            return "Embedding[baseUrl=" + baseUrl() + ", model=" + model() + ", dimensions=" + dimensions + "]";
        }
    }

    public record Ingestion(boolean onStartup, String location, int maxTokens, int overlapTokens) {
    }

    public record Search(int topK, double similarityThreshold, int staleAfterMonths) {
    }
}
