package com.segwanbiseo.server.domain.tax.calculator.condition;

import com.segwanbiseo.server.domain.tax.calculator.dto.input.TravelerConditions;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ConditionType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RuleCondition;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 출발 국가 조건 (예: EU 역외에서 들어올 때만 적용되는 한도)
 */
@Component
public class DepartureCountryConditionEvaluator implements ConditionEvaluator {

    @Override
    public Set<ConditionType> supports() {
        return Set.of(ConditionType.DEPARTURE_COUNTRY_IN, ConditionType.DEPARTURE_COUNTRY_NOT_IN);
    }

    @Override
    public ConditionResult evaluate(RuleCondition condition, TravelerConditions traveler, PolicySnapshot policy) {
        if (traveler.departureCountry() == null) {
            return ConditionResult.UNKNOWN;
        }
        boolean contained = condition.values().contains(traveler.departureCountry());
        return ConditionResult.of(condition.type() == ConditionType.DEPARTURE_COUNTRY_IN ? contained : !contained);
    }

    @Override
    public String requiredInput(ConditionType type) {
        return "departureCountry";
    }
}
