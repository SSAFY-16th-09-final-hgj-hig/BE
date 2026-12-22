package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

import java.math.BigDecimal;
import java.util.Set;

/**
 * 규칙 적용 조건 하나. 규칙의 조건은 모두 만족해야 한다(AND).
 */
public record RuleCondition(ConditionType type, BigDecimal number, Set<String> values) {

    public RuleCondition {
        values = values == null ? Set.of() : Set.copyOf(values);
    }

    public static RuleCondition of(ConditionType type, long number) {
        return new RuleCondition(type, BigDecimal.valueOf(number), null);
    }

    public static RuleCondition of(ConditionType type) {
        return new RuleCondition(type, null, null);
    }

    public static RuleCondition of(ConditionType type, Set<String> values) {
        return new RuleCondition(type, null, values);
    }
}
