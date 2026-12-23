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
    private BigDecimal standaloneTax = BigDecimal.ZERO;
    private List<RateSlice> rateSlices = List.of();
    private boolean deductFirst;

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
     * 이 물품 1개가 공제 없이 전부 과세될 때의 세금 (공제 배분 순서의 기준)
     */
    public BigDecimal standaloneTax() {
        return standaloneTax;
    }

    public void assignStandaloneTax(BigDecimal tax) {
        this.standaloneTax = tax;
    }

    /**
     * 물품 1개 안에서 세율이 달라지는 조각 (위 구간부터). 세율이 하나면 물품 전체가 조각 하나다.
     */
    public List<RateSlice> rateSlices() {
        return rateSlices.isEmpty()
            ? List.of(new RateSlice(BigDecimal.ZERO, BigDecimal.ONE, effectiveRate())) : rateSlices;
    }

    public void assignRateSlices(List<RateSlice> slices) {
        this.rateSlices = List.copyOf(slices);
    }

    /**
     * 실효 세율 = 혼자 과세될 때의 세금 / 금액. 같은 공제 금액으로 줄일 수 있는 세금의 크기다.
     */
    public BigDecimal effectiveRate() {
        return taxValue.signum() == 0 ? BigDecimal.ZERO : Decimals.div(standaloneTax, taxValue);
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
     * 이미 면세된 몫까지 포함해 전부 과세한다 (ALL_FULL)
     */
    public void taxEverything() {
        pool = BigDecimal.ZERO;
        exempt = BigDecimal.ZERO;
        taxable = BigDecimal.ONE;
        exemptedByRules.clear();
    }

    /**
     * 세율과 관계없이 먼저 공제하는 물품인지
     */
    public boolean deductFirst() {
        return deductFirst;
    }

    public void assignDeductFirst(boolean value) {
        this.deductFirst = value;
    }

    /**
     * 규칙을 시험 적용한 뒤 되돌리기 위한 현재 몫
     */
    public Shares shares() {
        return new Shares(pool, exempt, taxable, List.copyOf(exemptedByRules));
    }

    public void restore(Shares shares) {
        this.pool = shares.pool();
        this.exempt = shares.exempt();
        this.taxable = shares.taxable();
        this.exemptedByRules.clear();
        this.exemptedByRules.addAll(shares.exemptedByRules());
    }

    public record Shares(BigDecimal pool, BigDecimal exempt, BigDecimal taxable, List<String> exemptedByRules) {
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
