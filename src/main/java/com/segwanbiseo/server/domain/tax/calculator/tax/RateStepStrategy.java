package com.segwanbiseo.server.domain.tax.calculator.tax;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStepType;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/**
 * 비율 과세. 기준이 앞 단계 결과면 누적 과세가 된다 (예: 주세 = (과세 가격 + 관세) x 72%)
 */
@Component
public class RateStepStrategy implements TaxStepStrategy {

    @Override
    public TaxStepType type() {
        return TaxStepType.RATE;
    }

    @Override
    public BigDecimal compute(TaxStep step, BigDecimal base, TaxBase taxBase, StepContext context) {
        return base.multiply(step.rate());
    }
}
