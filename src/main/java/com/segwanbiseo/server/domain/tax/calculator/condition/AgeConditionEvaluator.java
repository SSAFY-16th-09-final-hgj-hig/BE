package com.segwanbiseo.server.domain.tax.calculator.condition;

import com.segwanbiseo.server.domain.tax.calculator.dto.input.TravelerConditions;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ConditionType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RuleCondition;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 나이 조건 (예: 한국 주류·담배 19세 이상, 일본 20세 이상)
 */
@Component
public class AgeConditionEvaluator implements ConditionEvaluator {

    @Override
    public Set<ConditionType> supports() {
        return Set.of(ConditionType.MIN_AGE, ConditionType.MAX_AGE);
    }

    @Override
    public ConditionResult evaluate(RuleCondition condition, TravelerConditions traveler, PolicySnapshot policy) {
        if (traveler.ageYears() == null) {
            return ConditionResult.UNKNOWN;
        }
        int limit = condition.number().intValueExact();
        boolean satisfied = condition.type() == ConditionType.MIN_AGE
            ? traveler.ageYears() >= limit
            : traveler.ageYears() <= limit;
        return ConditionResult.of(satisfied);
    }

    @Override
    public String requiredInput(ConditionType type) {
        return "ageYears";
    }
}
