package com.segwanbiseo.server.domain.tax.calculator.tax;

import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import java.math.BigDecimal;

/**
 * 세금 단계에 넣는 과세 대상 (품목 행의 과세 몫)
 *
 * @param taxableValue 과세 대상 금액 (세금 통화, 공제 후)
 */
public record TaxBase(TaxableItem item, BigDecimal taxableValue) {

    public boolean isEmpty() {
        return taxableValue.signum() == 0;
    }
}
