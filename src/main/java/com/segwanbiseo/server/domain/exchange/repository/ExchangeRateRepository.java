package com.segwanbiseo.server.domain.exchange.repository;

import com.segwanbiseo.server.domain.exchange.entity.ExchangeRate;
import com.segwanbiseo.server.domain.exchange.entity.RateSource;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExchangeRateRepository extends JpaRepository<ExchangeRate, Long> {

    /**
     * 기준일 이전에 시작한 환율 중 가장 최근 것. 기준일이 유효 기간 밖이면 직전 유효 환율로 대체된 것이다.
     */
    Optional<ExchangeRate> findFirstBySourceAndBaseCurrencyAndQuoteCurrencyAndValidFromLessThanEqualOrderByValidFromDesc(
        RateSource source, String baseCurrency, String quoteCurrency, LocalDate date);

    Optional<ExchangeRate> findBySourceAndBaseCurrencyAndQuoteCurrencyAndValidFrom(
        RateSource source, String baseCurrency, String quoteCurrency, LocalDate validFrom);

    /**
     * 출처에 저장된 가장 최근 고시 기간. 수집이 빠진 기간을 찾는 데 쓴다
     */
    Optional<ExchangeRate> findFirstBySourceOrderByValidFromDesc(RateSource source);
}
