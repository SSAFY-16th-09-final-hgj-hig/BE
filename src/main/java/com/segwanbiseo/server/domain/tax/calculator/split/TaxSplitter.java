package com.segwanbiseo.server.domain.tax.calculator.split;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeclarationScenario;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RoundingRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ItemAssessment;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RecipientShare;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ScenarioSplit;
import com.segwanbiseo.server.domain.tax.calculator.support.Decimals;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 수취자별 세액 분배 (FN-23, D4).
 *
 * 1. 품목을 수취자별로 모아 품목 합계(면세분 포함)와 공제 후 과세 대상 금액을 구한다.
 * 2. 최종 세액을 과세 대상 금액 비율로 나누고, 절사 단위에서 내림한다.
 * 3. 내림으로 남은 끝전은 본인 수취자에게 몰아 분담 세액 합계가 최종 세액과 정확히 같게 한다.
 * 4. 청구 금액 = 품목 합계 + 분담 세액.
 * 본인 수취자는 품목이 없어도 항상 첫 줄에 넣는다 (끝전을 받을 사람).
 */
public class TaxSplitter {

    public ScenarioSplit split(DeclarationScenario scenario, BigDecimal total, List<ItemAssessment> items,
                               Long selfRecipientId, RoundingRule rounding) {
        Map<Long, Totals> byRecipient = new LinkedHashMap<>();
        byRecipient.put(selfRecipientId, Totals.EMPTY);
        for (ItemAssessment item : items) {
            byRecipient.merge(item.recipientId(), Totals.of(item), Totals::plus);
        }
        BigDecimal weightTotal = byRecipient.values().stream()
            .map(Totals::taxable).reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<Long, BigDecimal> shares = new LinkedHashMap<>();
        BigDecimal allocated = BigDecimal.ZERO;
        for (Map.Entry<Long, Totals> entry : byRecipient.entrySet()) {
            BigDecimal share = weightTotal.signum() == 0 ? BigDecimal.ZERO
                : Decimals.div(total.multiply(entry.getValue().taxable()), weightTotal)
                    .setScale(rounding.scale(), RoundingMode.DOWN);
            shares.put(entry.getKey(), share);
            allocated = allocated.add(share);
        }
        shares.merge(selfRecipientId, total.subtract(allocated), BigDecimal::add);

        List<RecipientShare> result = new ArrayList<>();
        byRecipient.forEach((recipientId, totals) -> {
            BigDecimal share = shares.get(recipientId);
            result.add(new RecipientShare(recipientId, Decimals.report(totals.itemTotal()),
                Decimals.report(totals.taxable()), share, Decimals.report(totals.itemTotal().add(share))));
        });
        return new ScenarioSplit(scenario, result);
    }

    private record Totals(BigDecimal itemTotal, BigDecimal taxable) {

        static final Totals EMPTY = new Totals(BigDecimal.ZERO, BigDecimal.ZERO);

        static Totals of(ItemAssessment item) {
            return new Totals(item.exemptValue().add(item.taxableValue()), item.taxableValue());
        }

        Totals plus(Totals other) {
            return new Totals(itemTotal.add(other.itemTotal), taxable.add(other.taxable));
        }
    }
}
