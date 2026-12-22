package com.segwanbiseo.server.domain.tax.calculator.dto.result;

import java.util.List;
import java.util.Set;

/**
 * 한도 규칙 하나의 판정
 *
 * @param assumedStatus 판정 불가일 때, 부족한 조건을 만족한다고 가정한 결과
 * @param missingInputs 판정에 필요한데 없는 입력 (예: ageYears, volumeMl)
 * @param approximate   물품 선택을 정확히 풀지 못하고 근사로 처리했는지
 */
public record RuleEvaluation(
    String ruleCode,
    RuleStatus status,
    RuleStatus assumedStatus,
    Set<String> missingInputs,
    List<BucketUsage> buckets,
    boolean approximate
) {
}
