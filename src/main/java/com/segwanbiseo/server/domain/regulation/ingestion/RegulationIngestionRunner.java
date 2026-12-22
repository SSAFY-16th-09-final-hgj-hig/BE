package com.segwanbiseo.server.domain.regulation.ingestion;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 서버 시작 시 바뀐 규정 문서만 색인한다. 임베딩 API 장애로 색인에 실패해도 나머지 기능은 계속 제공한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "rag", name = {"enabled", "ingestion.on-startup"}, havingValue = "true")
public class RegulationIngestionRunner implements ApplicationRunner {

    private final RegulationIngestionService ingestionService;

    @Override
    public void run(ApplicationArguments args) {
        try {
            ingestionService.ingestAll();
        } catch (RuntimeException exception) {
            log.error("규정 문서 적재에 실패했습니다. 이전에 저장된 규정으로 서비스를 계속합니다.", exception);
        }
    }
}
