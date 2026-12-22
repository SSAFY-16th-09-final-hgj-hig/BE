package com.segwanbiseo.server.domain.exchange.collector;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 외부 출처에서 받은 환율 한 건 (단위 보정 후): baseCurrency 1 단위 = rate quoteCurrency
 */
public record FetchedRate(
    String baseCurrency,
    String quoteCurrency,
    BigDecimal rate,
    LocalDate validFrom,
    LocalDate validTo
) {
}
