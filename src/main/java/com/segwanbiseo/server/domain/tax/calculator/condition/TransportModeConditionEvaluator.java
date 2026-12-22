package com.segwanbiseo.server.domain.tax.calculator.condition;

import com.segwanbiseo.server.domain.tax.calculator.dto.input.TravelerConditions;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ConditionType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RuleCondition;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 이동 수단 조건 (예: 육로 입국은 한도가 다른 관할)
 */
@Component
public class TransportModeConditionEvaluator implements ConditionEvaluator {

    @Override
    public Set<ConditionType> supports() {
        return Set.of(ConditionType.TRANSPORT_MODE_IN);
    }

    @Override
    public ConditionResult evaluate(RuleCondition condition, TravelerConditions traveler, PolicySnapshot policy) {
        if (traveler.transportMode() == null) {
            return ConditionResult.UNKNOWN;
        }
        return ConditionResult.of(condition.values().contains(traveler.transportMode().name()));
    }

    @Override
    public String requiredInput(ConditionType type) {
        return "transportMode";
    }
}
