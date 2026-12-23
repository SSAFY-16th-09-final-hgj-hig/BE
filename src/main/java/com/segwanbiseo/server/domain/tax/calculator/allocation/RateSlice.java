package com.segwanbiseo.server.domain.tax.calculator.allocation;

import java.math.BigDecimal;

/**
 * 물품 1개의 금액을 세율 구간으로 나눈 조각. 공제는 금액의 윗부분부터 줄이므로 위 구간부터 나열한다.
 *
 * @param start 위에서부터 이 조각이 시작하는 위치 (물품 1개 = 1)
 * @param end   위에서부터 이 조각이 끝나는 위치
 * @param rate  이 조각을 공제하면 줄어드는 세금의 비율
 */
public record RateSlice(BigDecimal start, BigDecimal end, BigDecimal rate) {

    public BigDecimal size() {
        return end.subtract(start);
    }
}
