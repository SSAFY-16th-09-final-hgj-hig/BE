package com.segwanbiseo.server.domain.tax.calculator.allowance;

import com.segwanbiseo.server.domain.tax.calculator.allocation.AllocationUnit;
import com.segwanbiseo.server.domain.tax.calculator.allocation.LimitMeasure;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Comparison;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxationMode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * 면세 대상 물품 선택: 모든 한도(AND) 안에 들어가는 물품 조합 중 여행자에게 가장 유리한 조합을 면세한다.
 * 유리함은 (혼자 과세될 때 세금 합계, 금액 합계) 순으로 비교한다. 한도보다 비싼 물품 1개는 선택될 수 없어 전액 과세된다.
 *
 * 같은 품목 행의 물품은 똑같으므로 "행에서 몇 개를 고를지"를 분기 한정(branch and bound)으로 정확히 푼다.
 * 탐색 노드가 상한을 넘으면 세금이 큰 물품부터 담는 근사로 바꾸고 approximate 로 표시한다.
 */
@Component
public class ItemSelectionStrategy implements ExceedStrategy {

    static final int DEFAULT_NODE_LIMIT = 200_000;

    private final int nodeLimit;

    public ItemSelectionStrategy() {
        this(DEFAULT_NODE_LIMIT);
    }

    ItemSelectionStrategy(int nodeLimit) {
        this.nodeLimit = nodeLimit;
    }

    @Override
    public TaxationMode mode() {
        return TaxationMode.ITEM_SELECTION;
    }

    @Override
    public ExceedOutcome apply(ExceedContext context) {
        List<Group> groups = group(context);
        Search search = new Search(groups, context.limits(), context.rule().comparison(), nodeLimit);
        int[] counts = search.run();
        for (int i = 0; i < groups.size(); i++) {
            List<AllocationUnit> units = groups.get(i).units();
            for (int k = 0; k < counts[i]; k++) {
                units.get(k).exemptAll(context.rule().code());
            }
        }
        return search.approximate() ? ExceedOutcome.APPROXIMATE : ExceedOutcome.EXACT;
    }

    private List<Group> group(ExceedContext context) {
        Map<String, List<AllocationUnit>> byLine = new LinkedHashMap<>();
        for (AllocationUnit unit : context.bucketUnits()) {
            String key = unit.lineIndex() + ":" + unit.pool().stripTrailingZeros().toPlainString();
            byLine.computeIfAbsent(key, ignored -> new ArrayList<>()).add(unit);
        }
        List<Group> groups = new ArrayList<>();
        for (List<AllocationUnit> units : byLine.values()) {
            AllocationUnit sample = units.getFirst();
            BigDecimal[] measures = new BigDecimal[context.limits().size()];
            for (int l = 0; l < measures.length; l++) {
                measures[l] = context.limits().get(l).measureOne(sample).multiply(sample.pool());
            }
            groups.add(new Group(units, sample.standaloneTax().multiply(sample.pool()),
                sample.taxValue().multiply(sample.pool()), measures));
        }
        groups.sort(Comparator.comparing(Group::tax).reversed()
            .thenComparing(Comparator.comparing(Group::value).reversed()));
        return groups;
    }

    private record Group(List<AllocationUnit> units, BigDecimal tax, BigDecimal value, BigDecimal[] measures) {
    }

    private static final class Search {

        private final List<Group> groups;
        private final BigDecimal[] bases;
        private final Comparison comparison;
        private final int nodeLimit;
        private final BigDecimal[] suffixTax;
        private final BigDecimal[] suffixValue;
        private int[] best;
        private BigDecimal bestTax = BigDecimal.ZERO;
        private BigDecimal bestValue = BigDecimal.ZERO;
        private int nodes;
        private boolean aborted;

        private Search(List<Group> groups, List<LimitMeasure> limits, Comparison comparison, int nodeLimit) {
            this.groups = groups;
            this.bases = limits.stream().map(LimitMeasure::base).toArray(BigDecimal[]::new);
            this.comparison = comparison;
            this.nodeLimit = nodeLimit;
            this.best = new int[groups.size()];
            int n = groups.size();
            suffixTax = new BigDecimal[n + 1];
            suffixValue = new BigDecimal[n + 1];
            suffixTax[n] = BigDecimal.ZERO;
            suffixValue[n] = BigDecimal.ZERO;
            for (int i = n - 1; i >= 0; i--) {
                BigDecimal size = BigDecimal.valueOf(groups.get(i).units().size());
                suffixTax[i] = suffixTax[i + 1].add(groups.get(i).tax().multiply(size));
                suffixValue[i] = suffixValue[i + 1].add(groups.get(i).value().multiply(size));
            }
        }

        private int[] run() {
            BigDecimal[] used = zeros();
            dfs(0, used, BigDecimal.ZERO, BigDecimal.ZERO, new int[groups.size()]);
            if (aborted) {
                return greedy();
            }
            return best;
        }

        private boolean approximate() {
            return aborted;
        }

        private void dfs(int index, BigDecimal[] used, BigDecimal tax, BigDecimal value, int[] counts) {
            if (aborted || ++nodes > nodeLimit) {
                aborted = true;
                return;
            }
            if (better(tax, value, bestTax, bestValue)) {
                bestTax = tax;
                bestValue = value;
                best = counts.clone();
            }
            if (index == groups.size()) {
                return;
            }
            if (!better(tax.add(suffixTax[index]), value.add(suffixValue[index]), bestTax, bestValue)) {
                return;
            }
            Group group = groups.get(index);
            for (int k = maxFeasible(group, used); k >= 0; k--) {
                BigDecimal times = BigDecimal.valueOf(k);
                BigDecimal[] next = used.clone();
                for (int l = 0; l < bases.length; l++) {
                    next[l] = used[l].add(group.measures()[l].multiply(times));
                }
                counts[index] = k;
                dfs(index + 1, next, tax.add(group.tax().multiply(times)),
                    value.add(group.value().multiply(times)), counts);
                counts[index] = 0;
                if (aborted) {
                    return;
                }
            }
        }

        private int[] greedy() {
            int[] counts = new int[groups.size()];
            BigDecimal[] used = zeros();
            for (int i = 0; i < groups.size(); i++) {
                Group group = groups.get(i);
                int k = maxFeasible(group, used);
                counts[i] = k;
                for (int l = 0; l < bases.length; l++) {
                    used[l] = used[l].add(group.measures()[l].multiply(BigDecimal.valueOf(k)));
                }
            }
            return counts;
        }

        /**
         * 이미 고른 물품에 더해 이 행에서 최대 몇 개까지 한도 안에 넣을 수 있는지
         */
        private int maxFeasible(Group group, BigDecimal[] used) {
            int max = group.units().size();
            for (int l = 0; l < bases.length; l++) {
                BigDecimal measure = group.measures()[l];
                BigDecimal remaining = bases[l].subtract(used[l]);
                if (measure.signum() == 0) {
                    if (!comparison.within(used[l], bases[l])) {
                        return 0;
                    }
                    continue;
                }
                if (remaining.signum() < 0) {
                    return 0;
                }
                BigDecimal quotient = remaining.divide(measure, 0, RoundingMode.DOWN);
                int k = quotient.min(BigDecimal.valueOf(max)).intValueExact();
                while (k > 0 && !comparison.within(used[l].add(measure.multiply(BigDecimal.valueOf(k))), bases[l])) {
                    k--;
                }
                max = Math.min(max, k);
            }
            return Math.max(max, 0);
        }

        private BigDecimal[] zeros() {
            BigDecimal[] values = new BigDecimal[bases.length];
            Arrays.fill(values, BigDecimal.ZERO);
            return values;
        }

        private static boolean better(BigDecimal tax, BigDecimal value, BigDecimal bestTax, BigDecimal bestValue) {
            int compared = tax.compareTo(bestTax);
            return compared > 0 || (compared == 0 && value.compareTo(bestValue) > 0);
        }
    }
}
