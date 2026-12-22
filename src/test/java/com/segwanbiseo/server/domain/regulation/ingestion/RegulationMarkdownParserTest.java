package com.segwanbiseo.server.domain.regulation.ingestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.regulation.entity.TravelDirection;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RegulationMarkdownParserTest {

    private static final String VALID = """
        ---
        title: "향수 면세 한도"
        category: DUTY_FREE
        country_code: "KR"
        direction: ENTRY
        item_categories: [PERFUME]
        source_tier: B
        verification_status: VERIFIED
        language: ko
        source_url: "https://example.com/rule"
        effective_from: "2024-01-01"
        checked_date: "2026-12-22"
        ---

        ## 한도
        - 100mL
        """;

    private final RegulationMarkdownParser parser = new RegulationMarkdownParser();

    @Test
    void 메타데이터와_본문을_나눠_읽는다() {
        RegulationSource source = parser.parse("perfume.md", VALID);

        assertThat(source.title()).isEqualTo("향수 면세 한도");
        assertThat(source.direction()).isEqualTo(TravelDirection.ENTRY);
        assertThat(source.itemCategories()).containsExactly(ItemCategory.PERFUME);
        assertThat(source.effectiveFrom()).isEqualTo(LocalDate.of(2024, 1, 1));
        assertThat(source.body()).startsWith("## 한도").doesNotContain("---");
    }

    @Test
    void 줄바꿈이_CRLF여도_같은_결과가_나온다() {
        assertThat(parser.parse("a.md", VALID.replace("\n", "\r\n"))).isEqualTo(parser.parse("a.md", VALID));
    }

    @Test
    void 시행일은_없어도_된다() {
        RegulationSource source = parser.parse("a.md", VALID.replace("effective_from: \"2024-01-01\"\n", ""));

        assertThat(source.effectiveFrom()).isNull();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "direction: ENTRY|direction: INBOUND",
        "country_code: \"KR\"|country_code: \"korea\"",
        "source_url: \"https://example.com/rule\"|source_url: \"javascript:alert(1)\"",
        "verification_status: VERIFIED|memo: none",
        "item_categories: [PERFUME]|item_categories: PERFUME"
    })
    void 메타데이터가_잘못되면_파일_이름과_함께_실패한다(String before, String after) {
        assertThatThrownBy(() -> parser.parse("broken.md", VALID.replace(before, after)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageStartingWith("broken.md");
    }

    @Test
    void 메타데이터가_없는_문서는_거부한다() {
        assertThatThrownBy(() -> parser.parse("plain.md", "## 한도\n- 100mL"))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
