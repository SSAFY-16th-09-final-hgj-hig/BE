package com.segwanbiseo.server.global.config.rag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class RagPropertiesTest {

    @Test
    void RAG를_끄면_키가_없어도_설정을_만들_수_있다() {
        assertThatCode(() -> properties(false, "", "")).doesNotThrowAnyException();
    }

    @Test
    void RAG를_켰는데_API_키가_없으면_어떤_값이_빠졌는지_알려_준다() {
        assertThatThrownBy(() -> properties(true, "db-password", " "))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("GMS_API_KEY");
    }

    @Test
    void 설정을_출력해도_비밀번호와_API_키는_나오지_않는다() {
        assertThat(properties(true, "db-password", "secret-key").toString())
            .doesNotContain("db-password")
            .doesNotContain("secret-key");
    }

    @Test
    void 임베딩_공급자에_맞는_GMS_주소와_모델을_고른다() {
        RagProperties.Embedding gemini = new RagProperties.Embedding(
            EmbeddingProvider.GEMINI, "https://gms.example.com/gmsapi", "key", 1536, Duration.ofSeconds(1));
        RagProperties.Embedding openAi = new RagProperties.Embedding(
            EmbeddingProvider.OPENAI, "https://gms.example.com/gmsapi", "key", 1536, Duration.ofSeconds(1));

        assertThat(gemini.baseUrl()).isEqualTo("https://gms.example.com/gmsapi/generativelanguage.googleapis.com/v1beta");
        assertThat(gemini.model()).isEqualTo("gemini-embedding-2");
        assertThat(openAi.baseUrl()).isEqualTo("https://gms.example.com/gmsapi/api.openai.com/v1");
        assertThat(openAi.model()).isEqualTo("text-embedding-3-small");
    }

    private RagProperties properties(boolean enabled, String password, String apiKey) {
        return new RagProperties(
            enabled,
            new RagProperties.PgVector("jdbc:postgresql://localhost/test", "user", password),
            new RagProperties.Embedding(EmbeddingProvider.GEMINI, "https://example.com", apiKey, 1536, Duration.ofSeconds(1)),
            new RagProperties.Ingestion(false, "classpath*:none", 500, 60),
            new RagProperties.Search(5, 0.3, 6)
        );
    }
}
