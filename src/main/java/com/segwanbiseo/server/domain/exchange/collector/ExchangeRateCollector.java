package com.segwanbiseo.server.domain.exchange.collector;

import com.segwanbiseo.server.domain.exchange.entity.ExchangeRate;
import com.segwanbiseo.server.domain.exchange.repository.ExchangeRateRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.retry.RetryException;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.stereotype.Service;

/**
 * 모든 출처의 환율 수집.
 * 1. 저장된 마지막 기간 다음부터 오늘이 속한 기간까지 빠진 기간을 채운다 (처음이면 initialWeeks 기간 전부터).
 * 2. 오늘이 속한 기간은 매번 다시 받아 정정 고시를 반영한다.
 * 3. 일시적 오류는 간격을 늘려 가며 다시 시도하고, 끝내 실패한 기간은 기존 데이터를 그대로 둔다.
 *    조회 쪽은 그 기간에 직전 유효 환율을 쓰고 "대체"로 표시한다.
 * 4. 한 출처가 실패해도 다른 출처는 계속 수집한다.
 */
@Slf4j
@Service
public class ExchangeRateCollector {

    private final List<ExchangeRateProvider> providers;
    private final ExchangeRateWriter writer;
    private final ExchangeRateRepository exchangeRateRepository;
    private final CollectProperties properties;
    private final RetryTemplate retryTemplate;

    public ExchangeRateCollector(List<ExchangeRateProvider> providers, ExchangeRateWriter writer,
                                 ExchangeRateRepository exchangeRateRepository, CollectProperties properties) {
        this.providers = providers;
        this.writer = writer;
        this.exchangeRateRepository = exchangeRateRepository;
        this.properties = properties;
        this.retryTemplate = new RetryTemplate(RetryPolicy.builder()
            .maxRetries(properties.maxRetries())
            .delay(properties.retryDelay())
            .multiplier(2)
            .predicate(e -> e instanceof RateFetchException fetch && fetch.isRetryable())
            .build());
    }

    public List<CollectionResult> collect(LocalDate today) {
        return providers.stream().map(provider -> collect(provider, today)).toList();
    }

    private CollectionResult collect(ExchangeRateProvider provider, LocalDate today) {
        if (!provider.isEnabled()) {
            log.warn("환율 수집 건너뜀: {} 설정이 없습니다 (인증 키 등)", provider.source());
            return CollectionResult.skipped(provider.source());
        }
        List<LocalDate> dates = datesToFetch(provider, today);
        List<LocalDate> failed = new ArrayList<>();
        int created = 0;
        int updated = 0;
        int unchanged = 0;
        for (LocalDate date : dates) {
            try {
                List<FetchedRate> rates = retryTemplate.execute(() -> provider.fetch(date));
                if (rates.isEmpty()) {
                    log.warn("환율 수집 결과 없음 (아직 고시 전일 수 있음, 다음 수집에서 다시 받음): {} {}", provider.source(), date);
                    failed.add(date);
                    continue;
                }
                ExchangeRateWriter.Counts counts = writer.store(provider.source(), rates,
                    LocalDateTime.now(ZoneId.of(properties.zone())));
                created += counts.created();
                updated += counts.updated();
                unchanged += counts.unchanged();
            } catch (RetryException e) {
                log.error("환율 수집 실패 (기존 데이터 유지): {} {} - {}", provider.source(), date,
                    e.getLastException().getMessage(), e.getLastException());
                failed.add(date);
            }
        }
        CollectionResult result = new CollectionResult(provider.source(), false, dates, failed, created, updated,
            unchanged);
        log.info("환율 수집 완료: {} 기간 {}개 (실패 {}), 추가 {} 수정 {} 동일 {}", provider.source(), dates.size(),
            failed.size(), created, updated, unchanged);
        return result;
    }

    /**
     * 조회할 기준일. 기준일 하나로 그 날이 속한 기간 전체를 받으므로 기간 길이 간격으로 잡는다
     */
    List<LocalDate> datesToFetch(ExchangeRateProvider provider, LocalDate today) {
        int period = provider.periodDays();
        LocalDate start = exchangeRateRepository.findFirstBySourceOrderByValidFromDesc(provider.source())
            .map(ExchangeRate::getValidFrom)
            .map(latest -> latest.plusDays(period))
            .orElse(today.minusDays((long) period * (properties.initialWeeks() - 1)));

        LocalDate oldestAllowed = today.minusDays((long) period * (properties.maxBackfill() - 1));
        if (start.isBefore(oldestAllowed)) {
            log.warn("빠진 환율 기간이 많아 최근 {}개 기간만 채웁니다: {}", properties.maxBackfill(), provider.source());
            start = oldestAllowed;
        }

        List<LocalDate> dates = new ArrayList<>();
        for (LocalDate date = start; date.isBefore(today); date = date.plusDays(period)) {
            dates.add(date);
        }
        // 오늘이 속한 기간은 항상 다시 받는다. 위 간격 조회가 이미 같은 기간을 포함했으면 중복 호출하지 않는다
        if (dates.isEmpty() || !dates.getLast().plusDays(period).isAfter(today)) {
            dates.add(today);
        }
        return dates;
    }
}
