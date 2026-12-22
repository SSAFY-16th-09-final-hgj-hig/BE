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
     * @param context 품목 행을 공제 순서대로 처리하는 동안 유지되는 상태 (구간 세율의 누적 기준 금액)
     * @return 세금. 필요한 측정값이 없어 계산할 수 없으면 null
     */
    BigDecimal compute(TaxStep step, BigDecimal base, TaxBase taxBase, StepContext context);
}
