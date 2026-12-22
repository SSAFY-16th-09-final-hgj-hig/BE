package com.segwanbiseo.server.domain.regulation.ingestion;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

/**
 * 레포지토리에 있는 정제 문서를 모두 읽는다.
 */
@Component
@RequiredArgsConstructor
public class RegulationSourceLoader {

    private final RegulationMarkdownParser parser;

    public List<RegulationSource> load(String location) {
        try {
            Resource[] resources = new PathMatchingResourcePatternResolver().getResources(location);
            List<RegulationSource> sources = Arrays.stream(resources)
                .map(this::read)
                .sorted(Comparator.comparing(RegulationSource::sourceKey))
                .toList();

            requireUniqueTitles(sources);
            return sources;
        } catch (IOException exception) {
            throw new UncheckedIOException("규정 문서를 읽을 수 없습니다: " + location, exception);
        }
    }

    private RegulationSource read(Resource resource) {
        try {
            return parser.parse(resource.getFilename(), resource.getContentAsString(StandardCharsets.UTF_8));
        } catch (IOException exception) {
            throw new UncheckedIOException("규정 문서를 읽을 수 없습니다: " + resource.getFilename(), exception);
        }
    }

    // 제목으로 regulation_document 행을 찾기 때문에 제목이 겹치면 서로 덮어쓴다.
    private void requireUniqueTitles(List<RegulationSource> sources) {
        Set<String> titles = new HashSet<>();

        for (RegulationSource source : sources) {
            if (!titles.add(source.title())) {
                throw new IllegalArgumentException(source.sourceKey() + ": 제목이 다른 문서와 겹칩니다: " + source.title());
            }
        }
    }
}
