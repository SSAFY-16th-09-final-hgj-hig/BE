package com.segwanbiseo.server.domain.tax.calculator.tax;

import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.MeasureBasis;
import java.math.BigDecimal;

/**
 * 세금 단계에 넣는 과세 대상 (품목 행의 과세 몫, 또는 물품 1개 전체)
 *
 * @param taxableValue 과세 대상 금액 (세금 통화)
 * @param pieces       과세 대상 개수 (단위당 세액용)
 * @param volumeMl     과세 대상 용량. 품목에 용량이 없으면 null
 * @param massGram     과세 대상 중량. 품목에 중량이 없으면 null
 */
public record TaxBase(
    TaxableItem item,
    BigDecimal taxableValue,
    BigDecimal pieces,
    BigDecimal volumeMl,
    BigDecimal massGram
) {

    public boolean isEmpty() {
        return taxableValue.signum() == 0;
    }

    public BigDecimal measure(MeasureBasis basis) {
        return switch (basis) {
            case PIECE -> pieces;
            case VOLUME_ML -> volumeMl;
            case MASS_GRAM -> massGram;
        };
    }
}
