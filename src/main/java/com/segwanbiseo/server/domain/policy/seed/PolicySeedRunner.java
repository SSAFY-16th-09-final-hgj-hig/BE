package com.segwanbiseo.server.domain.policy.seed;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 서버 시작 시 아직 등록하지 않은 정책 데이터만 등록한다. 실패해도 나머지 기능은 계속 제공한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "policy.seed", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PolicySeedRunner implements ApplicationRunner {

    private final PolicySeedReader reader;
    private final PolicySeedRegistrar registrar;

    @Override
    public void run(ApplicationArguments args) {
        try {
            reader.readAll().forEach(this::register);
        } catch (RuntimeException e) {
            log.error("정책 데이터 파일을 읽지 못했습니다.", e);
        }
    }

    private void register(PolicySeed seed) {
        try {
            if (registrar.register(seed)) {
                log.info("정책을 등록했습니다: {}", seed.key());
            }
        } catch (RuntimeException e) {
            log.error("정책 등록에 실패했습니다: {}", seed.key(), e);
        }
    }
}
