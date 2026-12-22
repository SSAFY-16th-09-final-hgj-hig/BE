package com.segwanbiseo.server.domain.tax.calculator.condition;

import com.segwanbiseo.server.domain.tax.calculator.dto.input.TravelerConditions;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ConditionType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RuleCondition;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 거주자·비거주자 조건. 거주 국가가 관할 소속 국가면 거주자다.
 */
@Component
public class ResidencyConditionEvaluator implements ConditionEvaluator {

    @Override
    public Set<ConditionType> supports() {
        return Set.of(ConditionType.RESIDENT, ConditionType.NON_RESIDENT);
    }

    @Override
    public ConditionResult evaluate(RuleCondition condition, TravelerConditions traveler, PolicySnapshot policy) {
        if (traveler.residenceCountry() == null) {
            return ConditionResult.UNKNOWN;
        }
        boolean resident = policy.memberCountries().contains(traveler.residenceCountry());
        return ConditionResult.of(condition.type() == ConditionType.RESIDENT ? resident : !resident);
    }

    @Override
    public String requiredInput(ConditionType type) {
        return "residenceCountry";
    }
}
