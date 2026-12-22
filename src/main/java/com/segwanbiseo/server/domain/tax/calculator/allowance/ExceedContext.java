package com.segwanbiseo.server.domain.tax.calculator.allowance;

import com.segwanbiseo.server.domain.tax.calculator.allocation.AllocationUnit;
import com.segwanbiseo.server.domain.tax.calculator.allocation.LimitMeasure;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceRule;
import java.util.Comparator;
import java.util.List;

/**
 * 한도를 넘은 집계 단위 하나를 처리할 때 전략에 넘기는 정보
 *
 * @param rule           규칙
 * @param bucketUnits    한도를 넘은 집계 단위의 물품 (측정 가능한 물품만)
 * @param limits         기준 단위로 바꾼 한도
 * @param deductionOrder 공제 배분 순서
 * @param allUnits       계산 대상 물품 전체 (ALL_FULL 이 다른 규칙으로 면세된 물품까지 과세할 때 쓴다)
 */
public record ExceedContext(
    AllowanceRule rule,
    List<AllocationUnit> bucketUnits,
    List<LimitMeasure> limits,
    Comparator<AllocationUnit> deductionOrder,
    List<AllocationUnit> allUnits
) {
}
