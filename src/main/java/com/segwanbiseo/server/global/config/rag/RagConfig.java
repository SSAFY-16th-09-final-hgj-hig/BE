package com.segwanbiseo.server.global.config.rag;

import com.zaxxer.hikari.HikariDataSource;
import java.time.Duration;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingOptions;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore.PgDistanceType;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore.PgIndexType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 벡터 저장소(PGVector)와 임베딩 모델(GMS) 설정.
 *
 * <p>업무 데이터는 MySQL 을 그대로 쓴다. PGVector 쪽 DataSource 는 autowireCandidate = false 로 숨겨
 * JPA 와 Boot 자동 설정이 메인 DB 로 착각하지 않게 하고, PGVector 장애가 /actuator/health 전체를 DOWN 으로 만들지 않게 한다.
 * JdbcTemplate 은 이름(@Qualifier)으로만 주입받는다.
 */
@Configuration
@ConditionalOnProperty(prefix = "rag", name = "enabled", havingValue = "true")
public class RagConfig {

    public static final String PGVECTOR_JDBC_TEMPLATE = "pgVectorJdbcTemplate";
    public static final String VECTOR_TABLE = "regulation_chunk";

    private static final int MAX_POOL_SIZE = 5;
    private static final int MAX_RETRIES = 2;
    private static final Duration GEMINI_RETRY_DELAY = Duration.ofSeconds(1);

    @Bean(autowireCandidate = false)
    public HikariDataSource pgVectorDataSource(RagProperties properties) {
        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setPoolName("pgvector-pool");
        dataSource.setJdbcUrl(properties.pgvector().url());
        dataSource.setUsername(properties.pgvector().username());
        dataSource.setPassword(properties.pgvector().password());
        dataSource.setMaximumPoolSize(MAX_POOL_SIZE);
        return dataSource;
    }

    @Bean(name = PGVECTOR_JDBC_TEMPLATE, defaultCandidate = false)
    public JdbcTemplate pgVectorJdbcTemplate(RagProperties properties) {
        return new JdbcTemplate(pgVectorDataSource(properties));
    }

    @Bean
    public EmbeddingModel embeddingModel(RagProperties properties) {
        RagProperties.Embedding embedding = properties.embedding();

        return switch (embedding.provider()) {
            case GEMINI -> new GeminiEmbeddingModel(embedding.baseUrl(), embedding.apiKey(), embedding.model(),
                embedding.dimensions(), embedding.timeout(), GEMINI_RETRY_DELAY);
            case OPENAI -> openAiEmbeddingModel(embedding);
        };
    }

    private EmbeddingModel openAiEmbeddingModel(RagProperties.Embedding embedding) {
        return OpenAiEmbeddingModel.builder()
            .options(OpenAiEmbeddingOptions.builder()
                .baseUrl(embedding.baseUrl())
                .apiKey(embedding.apiKey())
                .model(embedding.model())
                .timeout(embedding.timeout())
                .maxRetries(MAX_RETRIES)
                .build())
            .build();
    }

    @Bean
    public PgVectorStore vectorStore(
        @Qualifier(PGVECTOR_JDBC_TEMPLATE) JdbcTemplate jdbcTemplate,
        EmbeddingModel embeddingModel,
        RagProperties properties
    ) {
        return PgVectorStore.builder(jdbcTemplate, embeddingModel)
            .vectorTableName(VECTOR_TABLE)
            .dimensions(properties.embedding().dimensions())
            .distanceType(PgDistanceType.COSINE_DISTANCE)
            // 청크가 수백 개 이하라 근사 인덱스(HNSW) 없이 전체를 정확히 비교한다. 느려지면 그때 측정하고 바꾼다.
            .indexType(PgIndexType.NONE)
            .initializeSchema(true)
            .build();
    }
}
