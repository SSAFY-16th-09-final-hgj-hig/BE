package com.segwanbiseo.server.domain.tax.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 통화별 금액 표시
 */
record Money(String currency) {

    BigDecimal round(BigDecimal amount) {
        int digits = Math.max(Currency.getInstance(currency).getDefaultFractionDigits(), 0);
        return amount.setScale(digits, RoundingMode.HALF_UP);
    }

    Map<String, BigDecimal> round(Map<String, BigDecimal> amounts) {
        Map<String, BigDecimal> rounded = new LinkedHashMap<>();
        amounts.forEach((key, value) -> rounded.put(key, round(value)));
        return rounded;
    }

    /**
     * 예: 1,365,970원, 12.50 EUR
     */
    String format(BigDecimal amount) {
        BigDecimal rounded = round(amount);
        String number = String.format("%,." + rounded.scale() + "f", rounded);
        return currency.equals("KRW") ? number + "원" : number + " " + currency;
    }
}
