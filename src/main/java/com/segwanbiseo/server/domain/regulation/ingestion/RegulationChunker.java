package com.segwanbiseo.server.domain.regulation.ingestion;

import java.util.ArrayList;
import java.util.List;
import org.springframework.ai.tokenizer.JTokkitTokenCountEstimator;
import org.springframework.ai.tokenizer.TokenCountEstimator;
import org.springframework.stereotype.Component;

/**
 * 소제목(##, ###) 단위로 먼저 나누고, 긴 소제목만 토큰 기준으로 한 번 더 나눈다.
 *
 * <p>Spring AI 의 TokenTextSplitter 는 조각 사이 겹침(overlap)을 지원하지 않고 표나 목록을 줄 중간에서 자를 수 있어,
 * 줄 단위로 묶는 방식을 직접 구현했다. 한 줄은 자르지 않으므로 아주 긴 줄은 최대 토큰 수를 넘을 수 있다.
 */
@Component
public class RegulationChunker {

    private static final String DEFAULT_SECTION = "개요";

    private final TokenCountEstimator tokenCounter = new JTokkitTokenCountEstimator();

    public List<RegulationChunk> chunk(String title, String body, int maxTokens, int overlapTokens) {
        if (overlapTokens >= maxTokens) {
            throw new IllegalArgumentException("overlapTokens 는 maxTokens 보다 작아야 합니다.");
        }

        List<RegulationChunk> chunks = new ArrayList<>();
        String section = DEFAULT_SECTION;
        List<String> lines = new ArrayList<>();

        for (String line : body.split("\n")) {
            if (line.startsWith("## ") || line.startsWith("### ")) {
                addSection(chunks, title, section, lines, maxTokens, overlapTokens);
                section = line.replaceFirst("^#+ ", "").strip();
                lines = new ArrayList<>();
            } else if (!line.isBlank()) {
                lines.add(line.stripTrailing());
            }
        }
        addSection(chunks, title, section, lines, maxTokens, overlapTokens);

        return chunks;
    }

    private void addSection(List<RegulationChunk> chunks, String title, String section, List<String> lines,
                            int maxTokens, int overlapTokens) {
        List<String> current = new ArrayList<>();
        int currentTokens = 0;

        for (String line : lines) {
            int lineTokens = tokenCounter.estimate(line);

            if (!current.isEmpty() && currentTokens + lineTokens > maxTokens) {
                chunks.add(toChunk(title, section, current));
                current = tail(current, Math.min(overlapTokens, maxTokens - lineTokens));
                currentTokens = current.stream().mapToInt(tokenCounter::estimate).sum();
            }
            current.add(line);
            currentTokens += lineTokens;
        }

        if (!current.isEmpty()) {
            chunks.add(toChunk(title, section, current));
        }
    }

    // 앞 조각의 마지막 줄들을 다음 조각에 겹쳐 넣어, 경계에서 조건과 예외가 끊기지 않게 한다.
    private List<String> tail(List<String> lines, int tokenBudget) {
        List<String> tail = new ArrayList<>();
        int tokens = 0;

        for (int i = lines.size() - 1; i >= 0; i--) {
            tokens += tokenCounter.estimate(lines.get(i));
            if (tokens > tokenBudget) {
                break;
            }
            tail.addFirst(lines.get(i));
        }
        return tail;
    }

    private RegulationChunk toChunk(String title, String section, List<String> lines) {
        return new RegulationChunk(section, "[" + title + " > " + section + "]\n" + String.join("\n", lines));
    }
}
