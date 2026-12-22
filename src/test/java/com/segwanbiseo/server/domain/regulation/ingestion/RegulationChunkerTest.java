package com.segwanbiseo.server.domain.regulation.ingestion;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tokenizer.JTokkitTokenCountEstimator;

class RegulationChunkerTest {

    private final RegulationChunker chunker = new RegulationChunker();

    @Test
    void 소제목마다_나누고_문서_제목과_소제목을_앞에_붙인다() {
        List<RegulationChunk> chunks = chunker.chunk("면세 한도", "## 술\n- 2L\n\n## 향수\n- 100mL", 500, 60);

        assertThat(chunks).containsExactly(
            new RegulationChunk("술", "[면세 한도 > 술]\n- 2L"),
            new RegulationChunk("향수", "[면세 한도 > 향수]\n- 100mL")
        );
    }

    @Test
    void 소제목_앞의_본문은_개요로_담는다() {
        assertThat(chunker.chunk("제목", "소개 문장\n## 술\n- 2L", 500, 60))
            .extracting(RegulationChunk::section)
            .containsExactly("개요", "술");
    }

    @Test
    void 긴_소제목은_최대_토큰을_넘지_않게_나누고_앞부분을_겹친다() {
        List<String> lines = IntStream.rangeClosed(1, 30).mapToObj(i -> "- 품목 " + i + "번은 신고해야 한다.").toList();

        List<RegulationChunk> chunks = chunker.chunk("제목", "## 목록\n" + String.join("\n", lines), 100, 30);

        assertThat(chunks).hasSizeGreaterThan(2);
        for (int i = 1; i < chunks.size(); i++) {
            String firstLine = chunks.get(i).content().split("\n")[1];
            assertThat(chunks.get(i - 1).content()).contains(firstLine);
        }
        assertThat(chunks).allSatisfy(chunk ->
            assertThat(new JTokkitTokenCountEstimator().estimate(chunk.content())).isLessThanOrEqualTo(130));
        // 나누면서 빠진 줄이 없어야 한다
        String all = chunks.stream().map(RegulationChunk::content).collect(Collectors.joining("\n"));
        assertThat(lines).allSatisfy(line -> assertThat(all).contains(line));
    }

    @Test
    void 최대_토큰보다_긴_한_줄도_잃지_않고_끝난다() {
        String longLine = "신고 대상 물품 ".repeat(100).strip();

        assertThat(chunker.chunk("제목", "## 목록\n- 짧은 줄\n" + longLine + "\n- 마지막 줄", 50, 10))
            .extracting(RegulationChunk::content)
            .anySatisfy(content -> assertThat(content).contains(longLine))
            .anySatisfy(content -> assertThat(content).contains("마지막 줄"));
    }
}
