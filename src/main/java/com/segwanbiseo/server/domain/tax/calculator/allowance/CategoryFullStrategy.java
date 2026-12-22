package com.segwanbiseo.server.domain.tax.calculator.allowance;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxationMode;
import org.springframework.stereotype.Component;

/**
 * 카테고리 전체 과세: 한도를 넘으면 이 규칙에서는 아무것도 면세하지 않는다.
 * onExcess 가 NEXT_RULES 면 "기준을 넘은 소액 면세 그룹은 기본 한도로 넘어간다"를 표현할 수 있다.
 */
@Component
public class CategoryFullStrategy implements ExceedStrategy {

    @Override
    public TaxationMode mode() {
        return TaxationMode.CATEGORY_FULL;
    }

    @Override
    public ExceedOutcome apply(ExceedContext context) {
        return ExceedOutcome.EXACT;
    }
}
