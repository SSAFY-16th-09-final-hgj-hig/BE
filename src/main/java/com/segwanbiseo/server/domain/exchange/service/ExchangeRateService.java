package com.segwanbiseo.server.domain.exchange.service;

import com.segwanbiseo.server.domain.exchange.entity.ExchangeRate;
import com.segwanbiseo.server.domain.exchange.entity.RateSource;
import com.segwanbiseo.server.domain.exchange.exception.ExchangeErrorCode;
import com.segwanbiseo.server.domain.exchange.repository.ExchangeRateRepository;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 기준일 환율 조회.
 * 1. 계산 관할의 공식 환율 출처를 먼저 쓰고, 없으면 다른 출처로 환산해 참고용으로 표시한다.
 * 2. 출처는 하나의 기준 통화로 표시하므로 두 외화 사이는 기준 통화를 거쳐 교차 환산한다.
 * 3. 기준일의 환율이 없으면 직전 유효 환율로 대체하고 대체 여부를 표시한다. 기준일 이후 환율은 쓰지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ExchangeRateService {

    // 교차 환산 비율의 소수 자릿수
    private static final int RATE_SCALE = 10;

    private final ExchangeRateRepository exchangeRateRepository;

    /**
     * @param jurisdictionCode 계산 관할 (예: KR). null 이면 공식 여부를 따지지 않는다
     */
    public RateQuote quote(String fromCurrency, String toCurrency, LocalDate date, String jurisdictionCode) {
        return findQuote(fromCurrency, toCurrency, date, jurisdictionCode)
            .orElseThrow(() -> new GeneralException(ExchangeErrorCode.EXCHANGE_RATE_NOT_FOUND));
    }

    /**
     * 환율이 없는 통화를 오류로 다루지 않을 때 쓴다 (세액 계산에서 그 품목만 제외)
     */
    public Optional<RateQuote> findQuote(String fromCurrency, String toCurrency, LocalDate date,
                                         String jurisdictionCode) {
        if (fromCurrency.equals(toCurrency)) {
            return Optional.of(RateQuote.identity(fromCurrency, date));
        }
        return sourcesInPriority(jurisdictionCode).stream()
            .map(source -> quoteFrom(source, fromCurrency, toCurrency, date, jurisdictionCode))
            .flatMap(Optional::stream)
            .findFirst();
    }

    private List<RateSource> sourcesInPriority(String jurisdictionCode) {
        return Arrays.stream(RateSource.values())
            .sorted(Comparator.comparing(source -> !source.isOfficialFor(jurisdictionCode)))
            .toList();
    }

    private Optional<RateQuote> quoteFrom(RateSource source, String from, String to, LocalDate date,
                                          String jurisdictionCode) {
        String pivot = source.getPivotCurrency();
        Optional<ExchangeRate> fromLeg = from.equals(pivot) ? Optional.empty() : findLeg(source, from, pivot, date);
        Optional<ExchangeRate> toLeg = to.equals(pivot) ? Optional.empty() : findLeg(source, to, pivot, date);
        if ((!from.equals(pivot) && fromLeg.isEmpty()) || (!to.equals(pivot) && toLeg.isEmpty())) {
            return Optional.empty();
        }

        // from 1 = fromRate pivot, to 1 = toRate pivot  ->  from 1 = fromRate / toRate to
        BigDecimal fromRate = fromLeg.map(ExchangeRate::getRate).orElse(BigDecimal.ONE);
        BigDecimal toRate = toLeg.map(ExchangeRate::getRate).orElse(BigDecimal.ONE);
        BigDecimal rate = toLeg.isEmpty() ? fromRate : fromRate.divide(toRate, RATE_SCALE, RoundingMode.HALF_EVEN);

        List<ExchangeRate> used = new ArrayList<>();
        fromLeg.ifPresent(used::add);
        toLeg.ifPresent(used::add);
        boolean substituted = used.stream().anyMatch(leg -> !leg.covers(date));
        return Optional.of(new RateQuote(from, to, date, rate, source,
            jurisdictionCode != null && source.isOfficialFor(jurisdictionCode),
            fromLeg.isPresent() && toLeg.isPresent(), substituted,
            used.stream().map(RateQuote.Leg::of).toList()));
    }

    private Optional<ExchangeRate> findLeg(RateSource source, String base, String quote, LocalDate date) {
        return exchangeRateRepository
            .findFirstBySourceAndBaseCurrencyAndQuoteCurrencyAndValidFromLessThanEqualOrderByValidFromDesc(
                source, base, quote, date);
    }
}
