package com.segwanbiseo.server.domain.tax.calculator.tax;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AdjustmentType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxAdjustment;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/**
 * 최저한: 기준 금액(TOTAL 이면 감면·가산·절사를 마친 예상 세액)이 threshold 미만이면 그 금액만큼 면제 (예: 세액이 1만 원 미만이면 징수하지 않음)
 */
@Component
public class WaiveBelowAdjustmentStrategy implements AdjustmentStrategy {

    @Override
    public AdjustmentType type() {
        return AdjustmentType.WAIVE_BELOW;
    }

    @Override
    public BigDecimal amount(TaxAdjustment adjustment, BigDecimal base) {
        return base.signum() > 0 && base.compareTo(adjustment.threshold()) < 0 ? base.negate() : BigDecimal.ZERO;
    }
}
