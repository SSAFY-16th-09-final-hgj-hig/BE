package com.segwanbiseo.server.domain.exchange.collector;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 환율 수집 설정
 *
 * @param enabled      정기 수집을 켤지 (테스트에서는 끈다)
 * @param cron         정기 수집 시각. 정정 고시를 반영하도록 매일 현재 기간을 다시 받는다
 * @param zone         cron 과 "오늘"의 기준 시간대
 * @param initialWeeks 저장된 환율이 없을 때 과거 몇 기간까지 채울지 (지난 여행 계산용)
 * @param maxBackfill  한 번에 채울 빠진 기간의 최대 개수 (API 호출 한도 보호)
 * @param maxRetries   일시적 오류일 때 다시 시도할 횟수
 * @param retryDelay   첫 재시도까지 기다릴 시간 (이후 2배씩 증가)
 */
@ConfigurationProperties(prefix = "exchange.collect")
public record CollectProperties(
    @DefaultValue("true") boolean enabled,
    @DefaultValue("0 10 6 * * *") String cron,
    @DefaultValue("Asia/Seoul") String zone,
    @DefaultValue("12") int initialWeeks,
    @DefaultValue("26") int maxBackfill,
    @DefaultValue("3") int maxRetries,
    @DefaultValue("2s") Duration retryDelay
) {
}
