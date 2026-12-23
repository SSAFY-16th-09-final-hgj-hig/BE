package com.segwanbiseo.server.domain.exchange.collector;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 환율 정기 수집. 매일 현재 기간을 다시 받고, 서버가 멈췄던 동안 빠진 기간도 채운다.
 * 서버 시작 직후에도 한 번 수집해 배포 직후 빈 테이블이 다음 날까지 비어 있지 않게 한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "exchange.collect", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ExchangeRateCollectScheduler {

    private static final long STARTUP_DELAY_SECONDS = 30;

    private final ExchangeRateCollector collector;
    private final CollectProperties properties;
    private final TaskScheduler taskScheduler;

    @Scheduled(cron = "${exchange.collect.cron:0 10 6 * * *}", zone = "${exchange.collect.zone:Asia/Seoul}")
    public void collectDaily() {
        run();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void collectOnStartup() {
        taskScheduler.schedule(this::run, Instant.now().plusSeconds(STARTUP_DELAY_SECONDS));
    }

    private void run() {
        try {
            collector.collect(LocalDate.now(ZoneId.of(properties.zone())));
        } catch (RuntimeException e) {
            // 수집 실패가 스케줄러 스레드를 멈추지 않게 한다
            log.error("환율 수집 중 예상하지 못한 오류", e);
        }
    }
}
