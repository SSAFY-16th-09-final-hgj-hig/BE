package com.segwanbiseo.server.global.config.rag;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * GMS 로 호출할 수 있는 임베딩 모델. 두 모델의 벡터는 서로 비교할 수 없어, 바꾸면 모든 규정을 다시 색인해야 한다.
 * (모델 이름이 문서 해시에 들어가므로 다음 적재 때 자동으로 다시 색인된다)
 */
@Getter
@RequiredArgsConstructor
public enum EmbeddingProvider {

    GEMINI("gemini-embedding-2", "/generativelanguage.googleapis.com/v1beta"),
    OPENAI("text-embedding-3-small", "/api.openai.com/v1");

    private final String model;
    private final String path;
}
