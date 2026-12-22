package com.segwanbiseo.server.domain.regulation.ingestion;

import static org.assertj.core.api.Assertions.assertThat;

import com.segwanbiseo.server.domain.regulation.entity.VerificationStatus;
import com.segwanbiseo.server.domain.regulation.service.GoldenQuestion;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * 레포지토리의 실제 정제 문서와 골든 질문 세트를 검사한다. (외부 API 없이 실행)
 */
class RegulationSourceFilesTest {

    private final List<RegulationSource> sources =
        new RegulationSourceLoader(new RegulationMarkdownParser()).load("classpath*:rag/regulations/*.md");

    @Test
    void 모든_정제_문서를_읽을_수_있다() {
        assertThat(sources).isNotEmpty();
    }

    @Test
    void 골든_질문의_근거가_검증된_문서_안에_실제로_있다() {
        Map<String, RegulationSource> byKey = sources.stream()
            .collect(Collectors.toMap(RegulationSource::sourceKey, Function.identity()));

        assertThat(GoldenQuestion.loadAll()).isNotEmpty().allSatisfy(question -> {
            RegulationSource source = byKey.get(question.expectedSource());
            assertThat(source).as(question.question()).isNotNull();
            assertThat(source.verificationStatus()).as(question.question()).isEqualTo(VerificationStatus.VERIFIED);
            assertThat(source.body()).as(question.question()).contains(question.expectedText());
        });
    }
}
