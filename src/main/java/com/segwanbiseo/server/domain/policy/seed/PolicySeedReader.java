package com.segwanbiseo.server.domain.policy.seed;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * 정책 데이터 파일을 읽는다. 항목 이름을 잘못 쓰면 무시하지 않고 오류를 낸다.
 */
@Component
public class PolicySeedReader {

    private static final String LOCATION = "classpath*:policy/*.json";

    private final JsonMapper jsonMapper = JsonMapper.builder()
        .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
        .build();

    /**
     * 파일 이름 순서대로 읽는다 (같은 관할이면 이름이 뒤인 파일이 더 새로운 버전)
     */
    public List<PolicySeed> readAll() {
        try {
            Resource[] resources = new PathMatchingResourcePatternResolver().getResources(LOCATION);
            Arrays.sort(resources, Comparator.comparing(Resource::getFilename));
            List<PolicySeed> seeds = new ArrayList<>();
            for (Resource resource : resources) {
                try (InputStream input = resource.getInputStream()) {
                    seeds.add(jsonMapper.readValue(input, PolicySeed.class));
                }
            }
            return seeds;
        } catch (IOException e) {
            throw new UncheckedIOException("정책 데이터 파일을 읽지 못했습니다.", e);
        }
    }
}
