package com.segwanbiseo.server.domain.exchange.collector;

import com.segwanbiseo.server.domain.exchange.entity.RateSource;
import java.time.LocalDate;
import java.util.List;

/**
 * 출처별 환율 수집기. 다른 관할의 세관 환율을 추가할 때 RateSource 값과 이 구현을 함께 추가한다.
 */
public interface ExchangeRateProvider {

    RateSource source();

    /**
     * 수집에 필요한 설정(인증 키 등)이 갖춰졌는지. 아니면 수집을 건너뛴다
     */
    boolean isEnabled();

    /**
     * 기준일이 속한 고시 기간의 환율
     *
     * @throws RateFetchException 수집 실패
     */
    List<FetchedRate> fetch(LocalDate date);

    /**
     * 출처의 고시 기간 길이 (일). 빠진 기간을 채울 때 이 간격으로 조회한다
     */
    int periodDays();
}
