package com.segwanbiseo.server.domain.tax.calculator.allowance;

import com.segwanbiseo.server.domain.tax.calculator.allocation.AllocationUnit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxationMode;
import org.springframework.stereotype.Component;

/**
 * 물품 전체 과세: 한도를 넘으면 다른 규칙으로 면세된 물품까지 모두 과세하고 계산을 끝낸다.
 */
@Component
public class AllFullStrategy implements ExceedStrategy {

    @Override
    public TaxationMode mode() {
        return TaxationMode.ALL_FULL;
    }

    @Override
    public ExceedOutcome apply(ExceedContext context) {
        context.allUnits().forEach(AllocationUnit::taxEverything);
        return ExceedOutcome.TERMINATE;
    }
}
