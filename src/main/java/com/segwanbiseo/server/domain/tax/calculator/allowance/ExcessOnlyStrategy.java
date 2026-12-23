package com.segwanbiseo.server.domain.tax.calculator.allowance;

import com.segwanbiseo.server.domain.tax.calculator.allocation.AllocationUnit;
import com.segwanbiseo.server.domain.tax.calculator.allocation.LimitMeasure;
import com.segwanbiseo.server.domain.tax.calculator.allocation.RateSlice;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxationMode;
import com.segwanbiseo.server.domain.tax.calculator.support.Decimals;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 초과분 과세: 한도만큼을 공제 순서대로 물품에 배분해 면세하고, 넘는 부분만 남긴다.
 * 예: USD 800 한도에 600 + 400 이면 앞 물품 600 전부, 뒤 물품 400 중 200 (몫 0.5) 을 면세한다.
 * 한도는 하나여야 한다 (여러 한도의 "초과분"은 정의되지 않으므로 정책 검증에서 막는다).
 */
@Component
public class ExcessOnlyStrategy implements ExceedStrategy {

    // 나눗셈 끝자리 오차로 순서가 바뀌지 않도록 비교 전에 정리하는 자릿수
    private static final int RATE_COMPARE_SCALE = 10;

    @Override
    public TaxationMode mode() {
        return TaxationMode.EXCESS_ONLY;
    }

    @Override
    public ExceedOutcome apply(ExceedContext context) {
        LimitMeasure limit = context.limits().getFirst();
        BigDecimal capacity = limit.base();
        for (Portion portion : portionsInOrder(context)) {
            if (capacity.signum() <= 0) {
                break;
            }
            AllocationUnit unit = portion.unit();
            BigDecimal perUnit = limit.measureOne(unit);
            if (perUnit.signum() == 0) {
                unit.exemptAll(context.rule().code());
                continue;
            }
            // 공제는 물품 금액의 위에서부터 줄이므로, 이미 면세된 몫을 뺀 나머지가 이 조각에 남은 몫이다
            BigDecimal available = Decimals.min(unit.pool(), portion.slice().end().subtract(unit.exempt()));
            if (available.signum() <= 0) {
                continue;
            }
            BigDecimal fraction = Decimals.min(available, Decimals.div(capacity, perUnit));
            unit.exempt(fraction, context.rule().code());
            capacity = capacity.subtract(fraction.multiply(perUnit));
        }
        return ExceedOutcome.EXACT;
    }

    /**
     * 물품을 공제 순서대로 나열한다. 물품 1개 안에서 세율이 나뉘는 물품이 있으면 세율이 높은 조각부터 공제한다.
     * 예: 45% 구간에 걸친 가방 2개는 두 가방의 45% 조각을 먼저 줄이고, 남은 한도로 15% 조각을 줄인다.
     */
    private static List<Portion> portionsInOrder(ExceedContext context) {
        List<Portion> portions = new ArrayList<>();
        context.bucketUnits().stream()
            .sorted(context.deductionOrder())
            .forEach(unit -> unit.rateSlices().forEach(slice -> portions.add(new Portion(unit, slice))));
        if (portions.size() > context.bucketUnits().size()) {
            // 먼저 공제할 물품, 세율이 높은 조각 순. 세율이 같으면 금액이 큰 조각부터. 금액도 같으면 위에서 정한 물품 순서를 지킨다 (안정 정렬)
            portions.sort(Comparator.comparing(Portion::deductFirst).thenComparing(Portion::comparableRate)
                .thenComparing(Portion::value).reversed());
        }
        return portions;
    }

    private record Portion(AllocationUnit unit, RateSlice slice) {

        boolean deductFirst() {
            return unit.deductFirst();
        }

        BigDecimal comparableRate() {
            return slice.rate().setScale(RATE_COMPARE_SCALE, RoundingMode.HALF_UP);
        }

        BigDecimal value() {
            return unit.taxValue().multiply(slice.size());
        }
    }
}
