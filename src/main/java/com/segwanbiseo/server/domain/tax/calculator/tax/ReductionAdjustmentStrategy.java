package com.segwanbiseo.server.domain.tax.calculator.tax;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AdjustmentType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxAdjustment;
import com.segwanbiseo.server.domain.tax.calculator.support.Decimals;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/**
 * 감면 (예: 자진신고 시 관세 30% 감면, 상한 20만 원)
 */
@Component
public class ReductionAdjustmentStrategy implements AdjustmentStrategy {

    @Override
    public AdjustmentType type() {
        return AdjustmentType.REDUCTION;
    }

    @Override
    public BigDecimal amount(TaxAdjustment adjustment, BigDecimal base) {
        BigDecimal reduction = base.multiply(adjustment.rate());
        if (adjustment.cap() != null) {
            reduction = Decimals.min(reduction, adjustment.cap());
        }
        return reduction.negate();
    }
}
