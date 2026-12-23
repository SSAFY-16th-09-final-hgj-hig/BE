package com.segwanbiseo.server.domain.tax.calculator.tax;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RoundingRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxAdjustment;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.AppliedAdjustment;
import com.segwanbiseo.server.domain.tax.calculator.support.Decimals;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 다음 세금을 계산하기 전에 적용하는 감면 (AdjustmentStage.BEFORE_NEXT_TAXES).
 *
 * 예) 자진신고 관세 감면: 관세를 30% 줄인 뒤 줄어든 관세로 주세·교육세·부가세를 계산한다.
 * 1. 묶음마다 감면 가능액 = 참조 세금 항목(절사 후) x 비율
 * 2. 상한은 신고 1건의 모든 물품이 함께 쓴다. 감면 1원당 줄어드는 전체 세금이 큰 묶음부터,
 *    같으면 감면 가능액(상한 이내)이 큰 묶음부터 배정한다.
 * 3. 배정한 감면액을 절사 전 세금에서 빼고 절사한 다음, 이어지는 세금을 다시 계산한다.
 */
public class StagedReductionEngine {

    // 나눗셈 끝자리 오차로 순서가 바뀌지 않도록 비교 전에 정리하는 자릿수
    private static final int BENEFIT_SCALE = 6;

    private final TaxStepEngine stepEngine;

    public StagedReductionEngine(TaxStepEngine stepEngine) {
        this.stepEngine = stepEngine;
    }

    /**
     * @param portions   계산 순서대로 정렬된 과세 묶음
     * @param reductions 적용할 감면 (순서대로)
     */
    public ScenarioComponents apply(List<List<TaxStep>> components, List<TaxPortion> portions, RoundingRule rounding,
                                    List<TaxAdjustment> reductions) {
        List<Map<String, BigDecimal>> reduced = new ArrayList<>();
        portions.forEach(ignored -> reduced.add(new LinkedHashMap<>()));
        List<LineTax> taxes = computeAll(components, portions, rounding, reduced);
        List<AppliedAdjustment> applied = new ArrayList<>();
        for (TaxAdjustment reduction : reductions) {
            applied.add(allocate(reduction, components, portions, rounding, reduced, taxes));
            taxes = computeAll(components, portions, rounding, reduced);
        }
        Map<String, BigDecimal> totals = new LinkedHashMap<>();
        taxes.forEach(tax -> tax.components().forEach((key, value) -> totals.merge(key, value, BigDecimal::add)));
        return new ScenarioComponents(totals, applied);
    }

    private AppliedAdjustment allocate(TaxAdjustment reduction, List<List<TaxStep>> components,
                                       List<TaxPortion> portions, RoundingRule rounding,
                                       List<Map<String, BigDecimal>> reduced, List<LineTax> taxes) {
        BigDecimal base = BigDecimal.ZERO;
        List<Candidate> candidates = new ArrayList<>();
        for (int i = 0; i < portions.size(); i++) {
            Map<String, BigDecimal> limits = new LinkedHashMap<>();
            for (String ref : reduction.baseRefs()) {
                BigDecimal amount = Decimals.nz(taxes.get(i).components().get(ref));
                base = base.add(amount);
                if (amount.signum() > 0) {
                    limits.put(ref, amount.multiply(reduction.rate()));
                }
            }
            BigDecimal limit = limits.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            if (limit.signum() > 0) {
                BigDecimal cappedLimit = reduction.cap() == null ? limit : Decimals.min(limit, reduction.cap());
                candidates.add(new Candidate(i, limits, cappedLimit,
                    benefit(components, portions.get(i).base(), reduced.get(i), limits, limit)));
            }
        }
        candidates.sort(Comparator.comparing(Candidate::benefit).thenComparing(Candidate::cappedLimit).reversed());

        BigDecimal remaining = reduction.cap();
        BigDecimal total = BigDecimal.ZERO;
        for (Candidate candidate : candidates) {
            for (Map.Entry<String, BigDecimal> entry : candidate.limits().entrySet()) {
                BigDecimal amount = remaining == null ? entry.getValue() : Decimals.min(entry.getValue(), remaining);
                reduced.get(candidate.index()).merge(entry.getKey(), amount, BigDecimal::add);
                total = total.add(amount);
                remaining = remaining == null ? null : remaining.subtract(amount);
            }
        }
        return new AppliedAdjustment(reduction.code(), reduction.type(), Decimals.report(base),
            Decimals.report(total.negate()));
    }

    /**
     * 감면 1원당 줄어드는 전체 세금. 뒤따르는 세금의 기준이 되는 관세일수록 크다 (절사는 순서 비교를 흐리므로 빼고 계산).
     */
    private BigDecimal benefit(List<List<TaxStep>> components, TaxBase base,
                               Map<String, BigDecimal> current, Map<String, BigDecimal> limits, BigDecimal limit) {
        Map<String, BigDecimal> next = new LinkedHashMap<>(current);
        limits.forEach((key, value) -> next.merge(key, value, BigDecimal::add));
        BigDecimal before = stepEngine.compute(components, base, new StepContext(), null, current).total();
        BigDecimal after = stepEngine.compute(components, base, new StepContext(), null, next).total();
        return before.subtract(after).divide(limit, BENEFIT_SCALE, RoundingMode.HALF_UP);
    }

    private List<LineTax> computeAll(List<List<TaxStep>> components, List<TaxPortion> portions, RoundingRule rounding,
                                     List<Map<String, BigDecimal>> reduced) {
        StepContext context = new StepContext();
        List<LineTax> taxes = new ArrayList<>();
        for (int i = 0; i < portions.size(); i++) {
            taxes.add(stepEngine.compute(components, portions.get(i).base(), context, rounding, reduced.get(i)));
        }
        return taxes;
    }

    private record Candidate(int index, Map<String, BigDecimal> limits, BigDecimal cappedLimit,
                             BigDecimal benefit) {
    }
}
