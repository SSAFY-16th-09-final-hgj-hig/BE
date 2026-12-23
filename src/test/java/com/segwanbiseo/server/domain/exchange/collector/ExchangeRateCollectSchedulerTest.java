package com.segwanbiseo.server.domain.exchange.collector;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

/**
 * 정기 수집을 켰을 때 스케줄러가 뜨고, 인증 키가 없으면 외부 호출 없이 건너뛰는지 확인
 */
@ActiveProfiles("test")
@SpringBootTest(properties = "exchange.collect.enabled=true")
class ExchangeRateCollectSchedulerTest {

    @Autowired
    private ApplicationContext context;

    @Test
    void 정기_수집을_켜면_스케줄러가_등록되고_인증키가_없으면_건너뛴다() {
        ExchangeRateCollectScheduler scheduler = context.getBean(ExchangeRateCollectScheduler.class);

        assertThatCode(scheduler::collectDaily).doesNotThrowAnyException();
        assertThat(context.getBean(ExchangeRateCollector.class).collect(LocalDate.now()))
            .allSatisfy(result -> assertThat(result.skipped()).isTrue());
    }
}
