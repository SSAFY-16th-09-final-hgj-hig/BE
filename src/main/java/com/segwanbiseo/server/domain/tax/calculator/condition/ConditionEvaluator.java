package com.segwanbiseo.server.domain.tax.calculator.condition;

import com.segwanbiseo.server.domain.tax.calculator.dto.input.TravelerConditions;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ConditionType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RuleCondition;
import java.util.Set;

/**
 * 규칙 적용 조건 판정 전략. 새 조건 종류는 이 인터페이스 구현을 추가해 확장한다.
 */
public interface ConditionEvaluator {

    Set<ConditionType> supports();

    ConditionResult evaluate(RuleCondition condition, TravelerConditions traveler, PolicySnapshot policy);

    /**
     * UNKNOWN 일 때 안내할 입력 이름
     */
    String requiredInput(ConditionType type);
}
