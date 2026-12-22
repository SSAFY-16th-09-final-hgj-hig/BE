package com.segwanbiseo.server.domain.tax.calculator.condition;

import com.segwanbiseo.server.domain.tax.calculator.dto.input.TravelerConditions;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ConditionType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RuleCondition;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 조건 종류별 판정 전략 묶음
 */
public class ConditionEvaluators {

    private final Map<ConditionType, ConditionEvaluator> evaluators = new EnumMap<>(ConditionType.class);

    public ConditionEvaluators(List<ConditionEvaluator> evaluators) {
        for (ConditionEvaluator evaluator : evaluators) {
            for (ConditionType type : evaluator.supports()) {
                this.evaluators.put(type, evaluator);
            }
        }
    }

    public static List<ConditionEvaluator> defaultEvaluators() {
        return List.of(
            new AgeConditionEvaluator(),
            new ResidencyConditionEvaluator(),
            new StayHoursConditionEvaluator(),
            new TransportModeConditionEvaluator(),
            new DepartureCountryConditionEvaluator(),
            new LastExemptionConditionEvaluator()
        );
    }

    public Set<ConditionType> supportedTypes() {
        return evaluators.keySet();
    }

    /**
     * 조건을 모두 판정한다. 하나라도 FALSE 면 FALSE, 아니고 UNKNOWN 이 있으면 UNKNOWN 이며
     * UNKNOWN 인 조건의 입력 이름을 missingInputs 에 담는다.
     */
    public ConditionResult evaluateAll(List<RuleCondition> conditions, TravelerConditions traveler,
                                       PolicySnapshot policy, Set<String> missingInputs) {
        boolean unknown = false;
        for (RuleCondition condition : conditions) {
            ConditionEvaluator evaluator = evaluators.get(condition.type());
            ConditionResult result = evaluator.evaluate(condition, traveler, policy);
            if (result == ConditionResult.FALSE) {
                return ConditionResult.FALSE;
            }
            if (result == ConditionResult.UNKNOWN) {
                unknown = true;
                missingInputs.add(evaluator.requiredInput(condition.type()));
            }
        }
        return unknown ? ConditionResult.UNKNOWN : ConditionResult.TRUE;
    }
}
