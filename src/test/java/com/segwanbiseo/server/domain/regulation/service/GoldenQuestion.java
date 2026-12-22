package com.segwanbiseo.server.domain.regulation.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.ClassPathResource;

/**
 * 검색 품질 평가용 질문 (질문 | 기대 문서 | 근거에 있어야 하는 표현)
 */
public record GoldenQuestion(String question, String expectedSource, String expectedText) {

    public static List<GoldenQuestion> loadAll() {
        try {
            return new ClassPathResource("rag/golden-set.csv").getContentAsString(StandardCharsets.UTF_8)
                .lines()
                .filter(line -> !line.isBlank() && !line.startsWith("#"))
                .map(line -> line.split("\\|"))
                .map(columns -> new GoldenQuestion(columns[0].strip(), columns[1].strip(), columns[2].strip()))
                .toList();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
