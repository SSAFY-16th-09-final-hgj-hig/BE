package com.segwanbiseo.server.domain.tax.calculator.tax;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStepType;
import java.math.BigDecimal;

/**
 * 세금 단계 계산 전략. 새 계산 방식은 TaxStepType 과 이 인터페이스 구현을 추가해 확장한다.
 */
public interface TaxStepStrategy {

    TaxStepType type();

    /**
     * @param base    참조 항목(baseRefs)을 합한 기준 금액
     * @param taxBase 품목 행의 과세 대상
     */
    BigDecimal compute(TaxStep step, BigDecimal base, TaxBase taxBase);
}
