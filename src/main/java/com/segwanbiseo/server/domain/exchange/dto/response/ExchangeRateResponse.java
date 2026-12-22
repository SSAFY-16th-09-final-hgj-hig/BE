package com.segwanbiseo.server.domain.exchange.dto.response;

import com.segwanbiseo.server.domain.exchange.entity.RateSource;
import com.segwanbiseo.server.domain.exchange.service.RateQuote;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ExchangeRateResponse(
    @Schema(description = "환산할 통화", example = "JPY") String fromCurrency,
    @Schema(description = "환산 결과 통화", example = "USD") String toCurrency,
    @Schema(description = "기준일", example = "2026-12-28") LocalDate date,
    @Schema(description = "fromCurrency 1 단위당 toCurrency", example = "0.0066") BigDecimal rate,
    @Schema(description = "환율 출처 (같은 통화면 null)", example = "KCS") RateSource source,
    @Schema(description = "출처 설명", example = "관세청 과세환율 (주간)") String sourceName,
    @Schema(description = "출처가 공식 환율인 관할", example = "KR") String sourceJurisdiction,
    @Schema(description = "요청한 관할의 세관 공식 환율인지 (관할을 지정하지 않으면 false)", example = "true")
    boolean official,
    @Schema(description = "참고용 환산인지 (official 의 반대)", example = "false") boolean referenceOnly,
    @Schema(description = "기준 통화를 거쳐 교차 환산했는지", example = "true") boolean crossed,
    @Schema(description = "기준일 환율이 없어 직전 유효 환율로 대체했는지", example = "false") boolean substituted,
    @Schema(description = "환산에 쓴 환율") List<RateLegResponse> legs
) {

    public static ExchangeRateResponse from(RateQuote quote) {
        RateSource source = quote.source();
        return new ExchangeRateResponse(quote.fromCurrency(), quote.toCurrency(), quote.date(), quote.rate(), source,
            source == null ? null : source.getDescription(), source == null ? null : source.getJurisdictionCode(),
            quote.official(), !quote.official(), quote.crossed(), quote.substituted(),
            quote.legs().stream().map(RateLegResponse::from).toList());
    }

    public record RateLegResponse(
        @Schema(description = "기준 통화", example = "JPY") String baseCurrency,
        @Schema(description = "표시 통화", example = "KRW") String quoteCurrency,
        @Schema(description = "기준 통화 1 단위당 표시 통화", example = "9.1234") BigDecimal rate,
        @Schema(description = "유효 시작일", example = "2026-12-27") LocalDate validFrom,
        @Schema(description = "유효 종료일", example = "2027-01-02") LocalDate validTo
    ) {

        static RateLegResponse from(RateQuote.Leg leg) {
            return new RateLegResponse(leg.baseCurrency(), leg.quoteCurrency(), leg.rate(), leg.validFrom(),
                leg.validTo());
        }
    }
}
