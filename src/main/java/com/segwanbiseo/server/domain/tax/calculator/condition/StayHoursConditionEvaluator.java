package com.segwanbiseo.server.domain.tax.calculator.condition;

import com.segwanbiseo.server.domain.tax.calculator.dto.input.TravelerConditions;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ConditionType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RuleCondition;
import java.math.BigDecimal;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 체류 시간 조건. 날짜만 알면 체류 시간은 [min, max] 구간이므로, 구간 전체가 조건을 만족할 때만 TRUE,
 * 구간 전체가 어긋날 때만 FALSE, 걸치면 UNKNOWN 이다.
 */
@Component
public class StayHoursConditionEvaluator implements ConditionEvaluator {

    @Override
    public Set<ConditionType> supports() {
        return Set.of(ConditionType.MIN_STAY_HOURS, ConditionType.MAX_STAY_HOURS_EXCLUSIVE);
    }

    @Override
    public ConditionResult evaluate(RuleCondition condition, TravelerConditions traveler, PolicySnapshot policy) {
        BigDecimal min = traveler.minStayHours();
        BigDecimal max = traveler.maxStayHours();
        BigDecimal hours = condition.number();
        if (condition.type() == ConditionType.MIN_STAY_HOURS) {
            if (min != null && min.compareTo(hours) >= 0) {
                return ConditionResult.TRUE;
            }
            if (max != null && max.compareTo(hours) < 0) {
                return ConditionResult.FALSE;
            }
            return ConditionResult.UNKNOWN;
        }
        if (max != null && max.compareTo(hours) < 0) {
            return ConditionResult.TRUE;
        }
        if (min != null && min.compareTo(hours) >= 0) {
            return ConditionResult.FALSE;
        }
        return ConditionResult.UNKNOWN;
    }

    @Override
    public String requiredInput(ConditionType type) {
        return "stayHours";
    }
}
