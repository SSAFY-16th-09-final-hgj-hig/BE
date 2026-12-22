package com.segwanbiseo.server.domain.tax.calculator.allowance;

import com.segwanbiseo.server.domain.tax.calculator.allocation.AllocationUnit;
import com.segwanbiseo.server.domain.tax.calculator.allocation.LimitMeasure;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxationMode;
import com.segwanbiseo.server.domain.tax.calculator.support.Decimals;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 초과분 과세: 한도만큼을 공제 순서대로 물품에 배분해 면세하고, 넘는 부분만 남긴다.
 * 예: USD 800 한도에 600 + 400 이면 앞 물품 600 전부, 뒤 물품 400 중 200 (몫 0.5) 을 면세한다.
 * 한도는 하나여야 한다 (여러 한도의 "초과분"은 정의되지 않으므로 정책 검증에서 막는다).
 */
@Component
public class ExcessOnlyStrategy implements ExceedStrategy {

    @Override
    public TaxationMode mode() {
        return TaxationMode.EXCESS_ONLY;
    }

    @Override
    public ExceedOutcome apply(ExceedContext context) {
        LimitMeasure limit = context.limits().getFirst();
        BigDecimal capacity = limit.base();
        List<AllocationUnit> ordered = context.bucketUnits().stream()
            .sorted(context.deductionOrder())
            .toList();
        for (AllocationUnit unit : ordered) {
            if (capacity.signum() <= 0) {
                break;
            }
            BigDecimal perUnit = limit.measureOne(unit);
            if (perUnit.signum() == 0) {
                unit.exemptAll(context.rule().code());
                continue;
            }
            BigDecimal fraction = Decimals.min(unit.pool(), Decimals.div(capacity, perUnit));
            unit.exempt(fraction, context.rule().code());
            capacity = capacity.subtract(fraction.multiply(perUnit));
        }
        return ExceedOutcome.EXACT;
    }
}
