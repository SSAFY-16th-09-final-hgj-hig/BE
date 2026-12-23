package com.segwanbiseo.server.domain.tax.calculator.tax;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AdjustmentType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxAdjustment;
import java.math.BigDecimal;

/**
 * 신고 상황별 세금 조정 전략. 새 조정 방식은 AdjustmentType 과 이 인터페이스 구현을 추가해 확장한다.
 */
public interface AdjustmentStrategy {

    AdjustmentType type();

    /**
     * @param base 참조 세금 항목(baseRefs)의 합계. TOTAL 은 전체 세액
     * @return 조정 금액 (감면은 음수, 가산은 양수)
     */
    BigDecimal amount(TaxAdjustment adjustment, BigDecimal base);
}
