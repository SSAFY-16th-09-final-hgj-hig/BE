package com.segwanbiseo.server.domain.exchange.collector;

import com.segwanbiseo.server.domain.exchange.entity.ExchangeRate;
import com.segwanbiseo.server.domain.exchange.entity.RateSource;
import com.segwanbiseo.server.domain.exchange.repository.ExchangeRateRepository;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 수집한 환율 저장. 같은 출처·통화·기간이 이미 있으면 값이 바뀐 경우에만 고친다 (정정 고시 반영).
 * 한 번 조회한 결과는 한 트랜잭션으로 저장해 일부만 들어가지 않게 한다.
 */
@Component
@RequiredArgsConstructor
public class ExchangeRateWriter {

    private final ExchangeRateRepository exchangeRateRepository;

    @Transactional
    public Counts store(RateSource source, List<FetchedRate> rates, LocalDateTime fetchedAt) {
        int created = 0;
        int updated = 0;
        int unchanged = 0;
        for (FetchedRate rate : rates) {
            var existing = exchangeRateRepository.findBySourceAndBaseCurrencyAndQuoteCurrencyAndValidFrom(
                source, rate.baseCurrency(), rate.quoteCurrency(), rate.validFrom());
            if (existing.isEmpty()) {
                exchangeRateRepository.save(ExchangeRate.builder()
                    .source(source)
                    .baseCurrency(rate.baseCurrency())
                    .quoteCurrency(rate.quoteCurrency())
                    .rate(rate.rate())
                    .validFrom(rate.validFrom())
                    .validTo(rate.validTo())
                    .fetchedAt(fetchedAt)
                    .build());
                created++;
            } else if (existing.get().getRate().compareTo(rate.rate()) != 0
                || !existing.get().getValidTo().equals(rate.validTo())) {
                existing.get().refresh(rate.rate(), rate.validTo(), fetchedAt);
                updated++;
            } else {
                unchanged++;
            }
        }
        return new Counts(created, updated, unchanged);
    }

    public record Counts(int created, int updated, int unchanged) {
    }
}
