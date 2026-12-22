package com.segwanbiseo.server.domain.tax.calculator.allowance;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxationMode;

/**
 * 한도를 넘었을 때 면세할 몫을 정하는 전략 (과세 방식 하나당 전략 하나). 전략은 면세할 몫만 정하고,
 * 남은 몫은 엔진이 규칙의 onExcess 에 따라 과세하거나 다음 규칙으로 넘긴다.
 */
public interface ExceedStrategy {

    TaxationMode mode();

    ExceedOutcome apply(ExceedContext context);
}
