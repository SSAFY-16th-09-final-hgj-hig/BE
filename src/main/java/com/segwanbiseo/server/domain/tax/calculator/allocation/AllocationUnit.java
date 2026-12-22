package com.segwanbiseo.server.domain.tax.calculator.allocation;

import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.MeasureBasis;
import com.segwanbiseo.server.domain.tax.calculator.support.Decimals;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 품목 행을 수량만큼 나눈 물품 1개. 물품 1개는 아직 정해지지 않은 몫(pool), 면세 몫(exempt),
 * 과세 몫(taxable)으로 나뉘며 세 몫의 합은 항상 1이다. 초과분 과세에서는 몫이 소수가 될 수 있다.
 */
public final class AllocationUnit {

    private final int lineIndex;
    private final int unitIndex;
    private final TaxableItem item;
    private final BigDecimal limitValue;
    private final BigDecimal taxValue;
    private final List<String> exemptedByRules = new ArrayList<>();
    private BigDecimal pool = BigDecimal.ONE;
    private BigDecimal exempt = BigDecimal.ZERO;
    private BigDecimal taxable = BigDecimal.ZERO;

    public AllocationUnit(int lineIndex, int unitIndex, TaxableItem item) {
        this.lineIndex = lineIndex;
        this.unitIndex = unitIndex;
        this.item = item;
        BigDecimal quantity = BigDecimal.valueOf(item.quantity());
        this.limitValue = Decimals.div(item.limitValue(), quantity);
        this.taxValue = Decimals.div(item.taxValue(), quantity);
    }

    public int lineIndex() {
        return lineIndex;
    }

    public int unitIndex() {
        return unitIndex;
    }

    public TaxableItem item() {
        return item;
    }

    /**
     * 물품 1개의 금액 (한도 통화)
     */
    public BigDecimal limitValue() {
        return limitValue;
    }

    /**
     * 물품 1개의 금액 (세금 통화)
     */
    public BigDecimal taxValue() {
        return taxValue;
    }

    public BigDecimal pool() {
        return pool;
    }

    public BigDecimal exempt() {
        return exempt;
    }

    public BigDecimal taxable() {
        return taxable;
    }

    public boolean inPool() {
        return pool.signum() > 0;
    }

    public List<String> exemptedByRules() {
        return exemptedByRules;
    }

    /**
     * 남은 몫 중 fraction 만큼 면세
     */
    public void exempt(BigDecimal fraction, String ruleCode) {
        BigDecimal moved = Decimals.min(fraction, pool);
        if (moved.signum() <= 0) {
            return;
        }
        pool = pool.subtract(moved);
        exempt = exempt.add(moved);
        if (!exemptedByRules.contains(ruleCode)) {
            exemptedByRules.add(ruleCode);
        }
    }

    public void exemptAll(String ruleCode) {
        exempt(pool, ruleCode);
    }

    /**
     * 남은 몫 전부 과세
     */
    public void taxRemaining() {
        taxable = taxable.add(pool);
        pool = BigDecimal.ZERO;
    }

    /**
     * 물품 1개의 측정값. 품목에 값이 없으면 null (개수는 입력이 없으면 1개)
     */
    public BigDecimal measure(MeasureBasis basis) {
        return switch (basis) {
            case PIECE -> item.piecesPerUnit() == null ? BigDecimal.ONE : item.piecesPerUnit();
            case VOLUME_ML -> item.volumeMlPerUnit();
            case MASS_GRAM -> item.massGramPerUnit();
        };
    }

    public String key() {
        return "item:" + item.itemId() + "#" + unitIndex;
    }
}
