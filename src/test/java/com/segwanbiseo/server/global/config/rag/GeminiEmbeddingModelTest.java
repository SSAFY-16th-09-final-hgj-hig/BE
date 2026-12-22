package com.segwanbiseo.server.global.config.rag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingOptions;
import org.springframework.ai.embedding.TokenCountBatchingStrategy;

/**
 * 가짜 HTTP 서버로 gemini-embedding-2 에 보내는 요청과 응답 처리를 확인한다.
 */
class GeminiEmbeddingModelTest {

    private static final String VECTOR = "{\"embedding\": {\"values\": [0.6, 0.8, 0.0]}}";

    private final List<String> bodies = new ArrayList<>();
    private final List<String> targets = new ArrayList<>();
    private final Deque<Integer> statuses = new ArrayDeque<>();
    private String apiKeyHeader;
    private String contentLength;
    private String responseBody = VECTOR;

    private HttpServer server;
    private GeminiEmbeddingModel embeddingModel;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            targets.add(exchange.getRequestURI().toString());
            bodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            apiKeyHeader = exchange.getRequestHeaders().getFirst("x-goog-api-key");
            contentLength = exchange.getRequestHeaders().getFirst("Content-Length");
            byte[] response = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(statuses.isEmpty() ? 200 : statuses.poll(), response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        embeddingModel = new GeminiEmbeddingModel("http://127.0.0.1:" + server.getAddress().getPort() + "/v1beta",
            "test-key", "gemini-embedding-2", 3, Duration.ofSeconds(5), Duration.ofMillis(1));
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void 질문은_검색_질문_형식으로_보낸다() {
        assertThat(embeddingModel.embed("향수 면세")).containsExactly(0.6f, 0.8f, 0.0f);

        assertThat(targets).containsExactly("/v1beta/models/gemini-embedding-2:embedContent");
        assertThat(bodies.getFirst())
            .contains("task: search result | query: 향수 면세")
            .contains("\"outputDimensionality\":3");
    }

    @Test
    void 문서는_제목을_붙인_문서_형식으로_하나씩_보낸다() {
        List<Document> documents = List.of(
            new Document("100mL", Map.of("title", "향수 한도")),
            new Document("2L", Map.of("title", "술 한도"))
        );

        List<float[]> vectors = embeddingModel.embed(
            documents, EmbeddingOptions.builder().build(), new TokenCountBatchingStrategy());

        assertThat(vectors).hasSize(2);
        assertThat(bodies).hasSize(2);
        assertThat(bodies.get(0)).contains("title: 향수 한도 | text: 100mL");
        assertThat(bodies.get(1)).contains("title: 술 한도 | text: 2L");
    }

    @Test
    void API_키는_주소가_아니라_헤더로_보낸다() {
        embeddingModel.embed("향수");

        assertThat(apiKeyHeader).isEqualTo("test-key");
        assertThat(targets.getFirst()).doesNotContain("test-key");
    }

    @Test
    void 요청_길이를_함께_보낸다() {
        embeddingModel.embed("향수");

        assertThat(contentLength).isEqualTo(String.valueOf(bodies.getFirst().getBytes(StandardCharsets.UTF_8).length));
    }

    @Test
    void 한도_초과와_서버_오류는_다시_시도한다() {
        statuses.addAll(List.of(429, 503));

        assertThat(embeddingModel.embed("향수")).hasSize(3);
        assertThat(bodies).hasSize(3);
    }

    @Test
    void 키가_틀리면_다시_시도하지_않고_실패한다() {
        statuses.add(401);

        assertThatThrownBy(() -> embeddingModel.embed("향수")).isInstanceOf(IllegalStateException.class);
        assertThat(bodies).hasSize(1);
    }

    @Test
    void 벡터_크기가_설정과_다르면_저장하지_않고_실패한다() {
        responseBody = "{\"embedding\": {\"values\": [0.6, 0.8]}}";

        assertThatThrownBy(() -> embeddingModel.embed("향수"))
            .hasStackTraceContaining("설정=3, 응답=2");
    }
}
