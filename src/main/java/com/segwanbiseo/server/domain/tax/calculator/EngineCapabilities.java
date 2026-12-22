package com.segwanbiseo.server.domain.tax.calculator;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AdjustmentType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ConditionType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStepType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxationMode;
import java.util.EnumSet;
import java.util.Set;

/**
 * 계산기에 등록된 전략이 처리할 수 있는 방식. 정책이 등록되지 않은 방식을 쓰면 계산 전에 거부한다
 * (모르는 방식을 조용히 건너뛰어 세금을 적게 안내하는 일을 막는다).
 */
record EngineCapabilities(
    Set<TaxationMode> modes,
    Set<ConditionType> conditions,
    Set<TaxStepType> stepTypes,
    Set<AdjustmentType> adjustmentTypes
) {

    EngineCapabilities {
        modes = Set.copyOf(modes);
        conditions = Set.copyOf(conditions);
        stepTypes = Set.copyOf(stepTypes);
        adjustmentTypes = Set.copyOf(adjustmentTypes);
    }

    static EngineCapabilities all() {
        return new EngineCapabilities(EnumSet.allOf(TaxationMode.class), EnumSet.allOf(ConditionType.class),
            EnumSet.allOf(TaxStepType.class), EnumSet.allOf(AdjustmentType.class));
    }
}
