package com.segwanbiseo.server.domain.exchange.service;

import com.segwanbiseo.server.domain.exchange.entity.ExchangeRate;
import com.segwanbiseo.server.domain.exchange.entity.RateSource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * 기준일의 환산 비율과 그 근거. fromCurrency 1 단위 = rate toCurrency.
 *
 * @param source      쓴 환율 출처 (같은 통화면 null)
 * @param official    계산 관할의 세관 공식 환율인지. 아니면 "참고용 환산"으로 표시해야 한다
 * @param crossed     출처의 기준 통화를 거쳐 교차 환산했는지 (예: JPY -> KRW -> USD)
 * @param substituted 기준일의 환율이 없어 직전 유효 환율로 대체했는지
 * @param legs        환산에 쓴 환율 (교차 환산이면 2개)
 */
public record RateQuote(
    String fromCurrency,
    String toCurrency,
    LocalDate date,
    BigDecimal rate,
    RateSource source,
    boolean official,
    boolean crossed,
    boolean substituted,
    List<Leg> legs
) {

    // 환산 금액의 중간 계산 소수 자릿수 (최종 절사는 관할 규칙)
    private static final int CONVERT_SCALE = 10;

    public static RateQuote identity(String currency, LocalDate date) {
        return new RateQuote(currency, currency, date, BigDecimal.ONE, null, true, false, false, List.of());
    }

    /**
     * 금액 환산. 교차 환산은 반올림된 rate 대신 원래 환율로 (금액 x from 환율 / to 환율) 계산해 오차를 줄인다.
     * 최종 반올림·절사는 관할 규칙에 따라 호출하는 쪽에서 한다.
     */
    public BigDecimal convert(BigDecimal amount) {
        if (!crossed) {
            return legs.isEmpty() || legs.getFirst().baseCurrency().equals(fromCurrency)
                ? amount.multiply(rate)
                : amount.divide(legs.getFirst().rate(), CONVERT_SCALE, RoundingMode.HALF_EVEN);
        }
        BigDecimal fromRate = legs.get(0).rate();
        BigDecimal toRate = legs.get(1).rate();
        return amount.multiply(fromRate).divide(toRate, CONVERT_SCALE, RoundingMode.HALF_EVEN);
    }

    /**
     * 환산에 쓴 환율 한 건: baseCurrency 1 단위 = rate quoteCurrency
     */
    public record Leg(String baseCurrency, String quoteCurrency, BigDecimal rate, LocalDate validFrom,
                      LocalDate validTo) {

        static Leg of(ExchangeRate rate) {
            return new Leg(rate.getBaseCurrency(), rate.getQuoteCurrency(), rate.getRate(), rate.getValidFrom(),
                rate.getValidTo());
        }
    }
}
