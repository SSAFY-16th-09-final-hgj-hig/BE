package com.segwanbiseo.server.domain.tax.calculator.dto.result;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeclarationScenario;
import java.util.List;

/**
 * 신고 상황별 수취자 분배 (분담 세액 합계 = 해당 상황의 최종 세액)
 */
public record ScenarioSplit(DeclarationScenario scenario, List<RecipientShare> shares) {
}
