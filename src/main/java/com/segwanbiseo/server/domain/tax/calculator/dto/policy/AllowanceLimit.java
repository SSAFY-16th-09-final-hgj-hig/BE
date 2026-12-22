package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 한도 하나. 같은 규칙 안의 여러 한도는 AND 로 묶인다.
 *
 * @param unit         원래 규정의 단위
 * @param value        원래 규정의 값 (예: 3 병, 200,000 엔)
 * @param unitSize     BOTTLE/OUNCE 의 기준 크기 (ml). 예) 일본 주류 1병 = 760ml
 * @param equivalences EQUIVALENT 단위에서 세부 분류별 환산 기준
 */
public record AllowanceLimit(
    AllowanceUnit unit,
    BigDecimal value,
    BigDecimal unitSize,
    Map<String, Equivalence> equivalences
) {

    public AllowanceLimit {
        equivalences = equivalences == null ? Map.of() : Map.copyOf(equivalences);
    }

    public static AllowanceLimit of(AllowanceUnit unit, BigDecimal value) {
        return new AllowanceLimit(unit, value, null, null);
    }

    public Dimension dimension() {
        return unit.dimension();
    }

    /**
     * 기준 단위(금액, ml, 개, g, 환산 단위)로 바꾼 한도 값
     */
    public BigDecimal baseValue() {
        BigDecimal factor = unit.requiresUnitSize() ? unitSize : unit.fixedFactor();
        return value.multiply(factor);
    }
}
