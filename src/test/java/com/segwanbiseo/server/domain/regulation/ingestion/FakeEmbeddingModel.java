package com.segwanbiseo.server.domain.regulation.ingestion;

import java.util.ArrayList;
import java.util.List;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

/**
 * 외부 API 없이 쓰는 임베딩. 글자 두 개씩 묶어 센 값을 벡터로 만들어, 같은 표현이 많을수록 가깝다.
 */
class FakeEmbeddingModel implements EmbeddingModel {

    private static final int DIMENSIONS = 1536;

    int embeddedTexts = 0;
    boolean broken = false;

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        if (broken) {
            throw new IllegalStateException("embedding api down");
        }

        List<Embedding> embeddings = new ArrayList<>();
        for (String text : request.getInstructions()) {
            embeddings.add(new Embedding(toVector(text), embeddings.size()));
            embeddedTexts++;
        }
        return new EmbeddingResponse(embeddings);
    }

    @Override
    public float[] embed(Document document) {
        return embed(document.getText());
    }

    private float[] toVector(String text) {
        float[] vector = new float[DIMENSIONS];
        vector[0] = 0.01f;  // 짧은 글도 0 벡터가 되지 않게 한다
        for (int i = 0; i < text.length() - 1; i++) {
            vector[Math.floorMod(text.substring(i, i + 2).hashCode(), DIMENSIONS)] += 1;
        }
        return vector;
    }
}
