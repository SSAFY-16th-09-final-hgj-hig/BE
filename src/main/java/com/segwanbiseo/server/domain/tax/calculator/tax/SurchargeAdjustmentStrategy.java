package com.segwanbiseo.server.domain.tax.calculator.tax;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AdjustmentType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxAdjustment;
import com.segwanbiseo.server.domain.tax.calculator.support.Decimals;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/**
 * 가산 (예: 미신고 적발 시 납부세액의 40% 가산세)
 */
@Component
public class SurchargeAdjustmentStrategy implements AdjustmentStrategy {

    @Override
    public AdjustmentType type() {
        return AdjustmentType.SURCHARGE;
    }

    @Override
    public BigDecimal amount(TaxAdjustment adjustment, BigDecimal base) {
        BigDecimal surcharge = base.multiply(adjustment.rate());
        return adjustment.cap() == null ? surcharge : Decimals.min(surcharge, adjustment.cap());
    }
}
