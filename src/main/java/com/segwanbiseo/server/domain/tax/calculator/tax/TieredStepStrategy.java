package com.segwanbiseo.server.domain.tax.calculator.tax;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStepType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxTier;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TierScope;
import com.segwanbiseo.server.domain.tax.calculator.support.Decimals;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/**
 * 구간 세율. 품목 행을 공제 순서대로 처리하며 기준 금액을 누적하고, 이 행의 기준 금액이 걸치는 구간마다 세율을 적용한다.
 * tierScope 가 UNIT 이면 누적하지 않고 물품마다 처음 구간부터 계산한다.
 * 예) 초과분 중 처음 1,000 까지 3%, 그 위로 10%
 */
@Component
public class TieredStepStrategy implements TaxStepStrategy {

    @Override
    public TaxStepType type() {
        return TaxStepType.TIERED;
    }

    @Override
    public BigDecimal compute(TaxStep step, BigDecimal base, TaxBase taxBase, StepContext context) {
        boolean perUnit = step.tierScope() == TierScope.UNIT;
        BigDecimal start = perUnit ? BigDecimal.ZERO : context.cumulative(step.component());
        BigDecimal end = start.add(base);
        BigDecimal tax = BigDecimal.ZERO;
        BigDecimal lower = BigDecimal.ZERO;
        for (TaxTier tier : step.tiers()) {
            BigDecimal upper = tier.upTo();
            BigDecimal from = Decimals.max(start, lower);
            BigDecimal to = upper == null ? end : Decimals.min(end, upper);
            if (to.compareTo(from) > 0) {
                tax = tax.add(to.subtract(from).multiply(tier.rate()));
            }
            if (upper == null) {
                break;
            }
            lower = upper;
        }
        if (!perUnit) {
            context.accumulate(step.component(), base);
        }
        return tax;
    }
}
