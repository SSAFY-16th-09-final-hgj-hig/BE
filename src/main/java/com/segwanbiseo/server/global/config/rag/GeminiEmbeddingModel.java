package com.segwanbiseo.server.global.config.rag;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.core.retry.RetryException;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * gemini-embedding-2 호출.
 *
 * <p>이 모델은 검색 용도를 옵션이 아니라 글 앞에 붙이는 형식으로 구분하고, 여러 글을 한 요청에 넣으면 벡터 하나로 합칠 수 있다.
 * 그래서 질문과 문서에 서로 다른 형식을 붙이고, 글 하나마다 한 번씩 호출한다.
 */
public class GeminiEmbeddingModel implements EmbeddingModel {

    private static final String API_KEY_HEADER = "x-goog-api-key";
    private static final int MAX_RETRIES = 2;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final RestClient restClient;
    private final RetryTemplate retryTemplate;
    private final String model;
    private final int dimensions;

    public GeminiEmbeddingModel(String baseUrl, String apiKey, String model, int dimensions, Duration timeout,
                                Duration retryDelay) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(timeout).build()
        );
        requestFactory.setReadTimeout(timeout);

        this.restClient = RestClient.builder()
            .requestFactory(requestFactory)
            .baseUrl(baseUrl)
            .defaultHeader(API_KEY_HEADER, apiKey)  // 주소(쿼리)에 넣으면 오류 로그에 키가 남을 수 있어 헤더로 보낸다
            .build();
        // 잘못된 키나 요청(4xx)은 다시 보내도 같으므로, 한도 초과(429)와 서버·네트워크 오류만 다시 시도한다
        this.retryTemplate = new RetryTemplate(RetryPolicy.builder()
            .maxRetries(MAX_RETRIES)
            .delay(retryDelay)
            .multiplier(2)
            .includes(HttpServerErrorException.class, HttpClientErrorException.TooManyRequests.class,
                ResourceAccessException.class)
            .build());
        this.model = model;
        this.dimensions = dimensions;
    }

    /**
     * 검색 질문을 임베딩한다. VectorStore 는 질문을 이 메서드로만 넘긴다.
     */
    @Override
    public float[] embed(String query) {
        return request("task: search result | query: " + query);
    }

    @Override
    public float[] embed(Document document) {
        return request(getEmbeddingContent(document));
    }

    /**
     * 저장할 문서를 임베딩할 때 쓰는 글. VectorStore 는 이 글을 모아 call() 로 넘긴다.
     */
    @Override
    public String getEmbeddingContent(Document document) {
        Object title = document.getMetadata().getOrDefault("title", "none");
        return "title: " + title + " | text: " + document.getText();
    }

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<Embedding> embeddings = new ArrayList<>();

        for (String text : request.getInstructions()) {
            embeddings.add(new Embedding(request(text), embeddings.size()));
        }
        return new EmbeddingResponse(embeddings);
    }

    @Override
    public int dimensions() {
        return dimensions;
    }

    private float[] request(String text) {
        try {
            return retryTemplate.execute(() -> post(text));
        } catch (RetryException exception) {
            throw new IllegalStateException("Gemini 임베딩 호출에 실패했습니다.", exception.getCause());
        }
    }

    private float[] post(String text) {
        // 미리 바이트로 바꿔 Content-Length 를 보낸다. 길이를 모르는 분할 전송(chunked)은 받지 않는 게이트웨이가 있다.
        byte[] body = jsonMapper.writeValueAsBytes(
            new GeminiRequest(new Content(List.of(new Part(text))), dimensions));

        GeminiResponse response = restClient.post()
            .uri("/models/{model}:embedContent", model)
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .retrieve()
            .body(GeminiResponse.class);

        if (response == null || response.embedding() == null || response.embedding().values() == null) {
            throw new IllegalStateException("Gemini 임베딩 응답에 벡터가 없습니다.");
        }

        float[] values = response.embedding().values();
        if (values.length != dimensions) {
            throw new IllegalStateException(
                "Gemini 임베딩 차원이 설정과 다릅니다. 설정=" + dimensions + ", 응답=" + values.length
            );
        }
        return values;
    }

    private record GeminiRequest(Content content, int outputDimensionality) {
    }

    private record Content(List<Part> parts) {
    }

    private record Part(String text) {
    }

    private record GeminiResponse(Values embedding) {
    }

    private record Values(float[] values) {
    }
}
