package com.segwanbiseo.server.domain.regulation.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.segwanbiseo.server.domain.regulation.dto.request.RegulationSearchCondition;
import com.segwanbiseo.server.domain.regulation.dto.response.RegulationSearchResult;
import com.segwanbiseo.server.domain.regulation.ingestion.IngestionResult;
import com.segwanbiseo.server.domain.regulation.ingestion.RegulationIngestionService;
import com.segwanbiseo.server.domain.regulation.ingestion.RegulationMarkdownParser;
import com.segwanbiseo.server.domain.regulation.ingestion.RegulationSource;
import com.segwanbiseo.server.domain.regulation.ingestion.RegulationSourceLoader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;

/**
 * 골든 질문 세트로 검색 품질을 측정한다. 실제 임베딩 API 비용이 들어 gradlew test 에서는 제외하고 gradlew ragEval 로만 실행한다.
 * 필터 없이 질문만으로 찾는 가장 어려운 조건을 잰다. 유사도 기준을 0 으로 두고 정답 점수를 출력하므로,
 * "무관 최고 점수" 와 "정답 최저 점수" 사이에서 rag.search.similarity-threshold 를 정한다.
 */
@Tag("rag-eval")
@SpringBootTest(properties = {
    "spring.config.import=optional:file:.env[.properties]",
    "rag.enabled=true",
    "rag.ingestion.on-startup=false",
    "rag.search.similarity-threshold=0"
})
@ActiveProfiles("test")
class RegulationGoldenSetEval {

    private static final double MIN_RECALL = 0.9;

    @Autowired
    private RegulationIngestionService ingestionService;

    @Autowired
    private RegulationSearchService searchService;

    @Test
    void 골든_질문의_기대_문서를_상위_5개_안에서_찾는다() {
        IngestionResult ingestion = ingestionService.ingestAll();
        assertThat(ingestion.failed()).isZero();

        Map<String, String> titles = new RegulationSourceLoader(new RegulationMarkdownParser())
            .load("classpath*:rag/regulations/*.md").stream()
            .collect(Collectors.toMap(RegulationSource::sourceKey, RegulationSource::title));

        List<GoldenQuestion> questions = GoldenQuestion.loadAll();
        int found = 0;
        int first = 0;
        double lowestScore = 1;

        for (GoldenQuestion question : questions) {
            List<RegulationSearchResult> results =
                searchService.search(RegulationSearchCondition.of(question.question()));
            String expectedTitle = titles.get(question.expectedSource());
            int rank = rank(results, expectedTitle, question.expectedText());

            double score = rank > 0 ? results.get(rank - 1).score() : 0;

            if (rank > 0) {
                found++;
                lowestScore = Math.min(lowestScore, score);
            }
            if (rank == 1) {
                first++;
            }
            System.out.printf("[%s] 순위=%d, 정답 점수=%.3f, %s%n", rank > 0 ? "O" : "X", rank, score, question.question());
        }

        double recall = (double) found / questions.size();
        System.out.printf("Recall@5 = %.3f (%d/%d), 1위 적중 = %.3f, 정답 최저 점수 = %.3f%n", recall, found,
            questions.size(), (double) first / questions.size(), lowestScore);

        assertThat(recall).isGreaterThanOrEqualTo(MIN_RECALL);
    }

    @Test
    void 규정과_무관한_질문의_최고_점수를_측정한다() throws IOException {
        assertThat(ingestionService.ingestAll().failed()).isZero();

        List<String> questions = new ClassPathResource("rag/unrelated-questions.txt")
            .getContentAsString(StandardCharsets.UTF_8)
            .lines()
            .filter(line -> !line.isBlank() && !line.startsWith("#"))
            .toList();
        double highestScore = 0;

        for (String question : questions) {
            List<RegulationSearchResult> results = searchService.search(RegulationSearchCondition.of(question));
            double score = results.isEmpty() ? 0 : results.getFirst().score();

            highestScore = Math.max(highestScore, score);
            System.out.printf("[무관] 1위 점수=%.3f, %s%n", score, question);
        }
        System.out.printf("[무관] 최고 점수 = %.3f%n", highestScore);
    }

    // 기대 문서의 조각이면서 답의 근거 표현까지 들어 있어야 찾은 것으로 본다.
    private int rank(List<RegulationSearchResult> results, String expectedTitle, String expectedText) {
        for (int i = 0; i < results.size(); i++) {
            RegulationSearchResult result = results.get(i);
            if (result.title().equals(expectedTitle) && result.content().contains(expectedText)) {
                return i + 1;
            }
        }
        return 0;
    }
}
