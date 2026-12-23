package com.segwanbiseo.server.domain.tax.calculator.condition;

import com.segwanbiseo.server.domain.tax.calculator.dto.input.TravelerConditions;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ConditionType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RuleCondition;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 나이 조건 (예: 일본 주류·담배 만 20세 이상, 한국 주류·담배 연 나이 19세 이상)
 */
@Component
public class AgeConditionEvaluator implements ConditionEvaluator {

    @Override
    public Set<ConditionType> supports() {
        return Set.of(ConditionType.MIN_AGE, ConditionType.MAX_AGE, ConditionType.MIN_YEAR_AGE);
    }

    @Override
    public ConditionResult evaluate(RuleCondition condition, TravelerConditions traveler, PolicySnapshot policy) {
        Integer age = condition.type() == ConditionType.MIN_YEAR_AGE ? traveler.yearAge() : traveler.ageYears();
        if (age == null) {
            return ConditionResult.UNKNOWN;
        }
        int limit = condition.number().intValueExact();
        return ConditionResult.of(condition.type() == ConditionType.MAX_AGE ? age <= limit : age >= limit);
    }

    @Override
    public String requiredInput(ConditionType type) {
        return type == ConditionType.MIN_YEAR_AGE ? "yearAge" : "ageYears";
    }
}
