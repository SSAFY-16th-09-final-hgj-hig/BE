package com.segwanbiseo.server.domain.tax.calculator.condition;

import com.segwanbiseo.server.domain.tax.calculator.dto.input.TravelerConditions;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ConditionType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RuleCondition;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 마지막 면세 사용 후 경과 일수 조건 (예: 미국 30일 규칙)
 */
@Component
public class LastExemptionConditionEvaluator implements ConditionEvaluator {

    @Override
    public Set<ConditionType> supports() {
        return Set.of(ConditionType.MIN_DAYS_SINCE_LAST_EXEMPTION);
    }

    @Override
    public ConditionResult evaluate(RuleCondition condition, TravelerConditions traveler, PolicySnapshot policy) {
        if (traveler.daysSinceLastExemption() == null) {
            return ConditionResult.UNKNOWN;
        }
        return ConditionResult.of(traveler.daysSinceLastExemption() >= condition.number().intValueExact());
    }

    @Override
    public String requiredInput(ConditionType type) {
        return "daysSinceLastExemption";
    }
}
