package com.segwanbiseo.server.domain.tax.calculator.tax;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStepType;
import com.segwanbiseo.server.domain.tax.calculator.support.Decimals;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/**
 * 단위당 정액. 과세 몫의 측정값 / perQuantity x amountPerUnit (예: 리터당 200 엔, 20개비당 594 원)
 */
@Component
public class PerUnitStepStrategy implements TaxStepStrategy {

    @Override
    public TaxStepType type() {
        return TaxStepType.PER_UNIT;
    }

    @Override
    public BigDecimal compute(TaxStep step, BigDecimal base, TaxBase taxBase, StepContext context) {
        BigDecimal measured = taxBase.measure(step.unitBasis());
        if (measured == null) {
            return null;
        }
        return Decimals.div(measured, step.perQuantity()).multiply(step.amountPerUnit());
    }
}
