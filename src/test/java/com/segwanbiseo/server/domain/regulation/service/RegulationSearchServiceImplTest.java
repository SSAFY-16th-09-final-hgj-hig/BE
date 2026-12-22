package com.segwanbiseo.server.domain.regulation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.segwanbiseo.server.domain.regulation.dto.request.RegulationSearchCondition;
import com.segwanbiseo.server.domain.regulation.exception.RegulationErrorCode;
import com.segwanbiseo.server.global.config.rag.RagProperties;
import com.segwanbiseo.server.global.exception.GeneralException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

class RegulationSearchServiceImplTest {

    private final VectorStore vectorStore = mock(VectorStore.class);
    private final RegulationSearchServiceImpl searchService = new RegulationSearchServiceImpl(
        vectorStore,
        new RagProperties(false, null, null, null, new RagProperties.Search(5, 0.3, 6))
    );

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void 검색어가_비어_있으면_임베딩을_호출하지_않고_거부한다(String query) {
        assertErrorCode(query, RegulationErrorCode.INVALID_QUERY);
        verifyNoInteractions(vectorStore);
    }

    @Test
    void 검색어가_500자를_넘으면_임베딩을_호출하지_않고_거부한다() {
        assertErrorCode("가".repeat(501), RegulationErrorCode.INVALID_QUERY);
        verifyNoInteractions(vectorStore);
    }

    @Test
    void 임베딩이나_벡터_DB_장애는_503으로_바꾼다() {
        given(vectorStore.similaritySearch(any(SearchRequest.class))).willThrow(new IllegalStateException("timeout"));

        assertErrorCode("향수 면세", RegulationErrorCode.SEARCH_UNAVAILABLE);
    }

    private void assertErrorCode(String query, RegulationErrorCode expected) {
        assertThatThrownBy(() -> searchService.search(RegulationSearchCondition.of(query)))
            .isInstanceOfSatisfying(GeneralException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(expected));
    }
}
