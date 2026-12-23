package com.segwanbiseo.server.domain.tax.calculator.allowance;

import com.segwanbiseo.server.domain.tax.calculator.allocation.AllocationUnit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleEvaluation;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleStatus;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/**
 * 하나만 쓸 수 있는 규칙 중 하나를 시험 적용한 결과. 적용한 뒤 물품 상태는 되돌린다.
 *
 * @param savedTax    이 규칙으로 면세할 때 줄어드는 세금 (물품이 혼자 과세될 때의 세금 기준)
 * @param exemptValue 이 규칙으로 면세되는 금액
 */
record ExclusiveTrial(AllowanceRule rule, RuleEvaluation evaluation, BigDecimal savedTax, BigDecimal exemptValue) {

    static final Comparator<ExclusiveTrial> BY_BENEFIT = Comparator.comparing(ExclusiveTrial::savedTax)
        .thenComparing(ExclusiveTrial::exemptValue);

    static ExclusiveTrial run(AllowanceRule rule, List<AllocationUnit> units, Supplier<RuleEvaluation> apply) {
        List<AllocationUnit.Shares> before = units.stream().map(AllocationUnit::shares).toList();
        RuleEvaluation evaluation = apply.get();
        BigDecimal savedTax = BigDecimal.ZERO;
        BigDecimal exemptValue = BigDecimal.ZERO;
        for (int i = 0; i < units.size(); i++) {
            AllocationUnit unit = units.get(i);
            BigDecimal exempted = unit.exempt().subtract(before.get(i).exempt());
            savedTax = savedTax.add(unit.standaloneTax().multiply(exempted));
            exemptValue = exemptValue.add(unit.taxValue().multiply(exempted));
            unit.restore(before.get(i));
        }
        return new ExclusiveTrial(rule, evaluation, savedTax, exemptValue);
    }

    /**
     * 해당 품목이 있고 적용 조건도 만족하는지. 아니면 고를 대상이 아니다
     */
    boolean applicable() {
        return evaluation.assumedStatus() != RuleStatus.NO_ITEMS && evaluation.assumedStatus() != RuleStatus.INELIGIBLE;
    }
}
