package com.segwanbiseo.server.domain.tax.calculator;

import static java.math.BigDecimal.valueOf;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AggregationScope;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceLimit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceUnit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Comparison;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeductionOrder;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Disposition;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ItemSelector;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RoundingRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxationMode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Set;

/**
 * 계산기 테스트용 정책·품목. 정책 숫자는 엔진 동작을 보이기 위한 테스트 데이터이며 공식 정책이 아니다
 * (공식 정책은 #24 시드에서 출처와 함께 관리한다).
 */
final class Fixtures {

    static final long SELF = 10L;
    static final BigDecimal KRW_PER_USD = valueOf(1400);

    private Fixtures() {
    }

    /**
     * 한국형 기본 한도: 모든 품목 합계 USD 800, 초과분만 과세
     */
    static AllowanceRule krGeneral(Comparison comparison) {
        return new AllowanceRule("KR_GENERAL", 30, ItemSelector.all(),
            List.of(AllowanceLimit.of(AllowanceUnit.AMOUNT, valueOf(800))), AggregationScope.SELECTOR, comparison,
            TaxationMode.EXCESS_ONLY, Disposition.TAXABLE, Disposition.TAXABLE, List.of());
    }

    static PolicySnapshot policy(AllowanceRule... rules) {
        return new PolicySnapshot("KR", Set.of("KR"), "USD", "KRW", new RoundingRule(0, RoundingMode.DOWN),
            DeductionOrder.HIGHEST_RATE_FIRST, List.of(rules), List.of(), List.of());
    }

    static PolicySnapshot kr() {
        return policy(krGeneral(Comparison.LTE));
    }

    static ItemBuilder item(long id, ItemCategory category) {
        return new ItemBuilder(id, category);
    }

    static final class ItemBuilder {

        private final long id;
        private final ItemCategory category;
        private long recipientId = SELF;
        private String subcategory;
        private String groupKey;
        private String taxClass;
        private int quantity = 1;
        private BigDecimal limitValue = BigDecimal.ZERO;
        private BigDecimal taxValue = BigDecimal.ZERO;
        private BigDecimal volumeMl;
        private BigDecimal massGram;
        private BigDecimal pieces;
        private BigDecimal alcohol;

        private ItemBuilder(long id, ItemCategory category) {
            this.id = id;
            this.category = category;
        }

        /**
         * 행 합계 금액. 한도 통화 USD, 세금 통화 KRW (1 USD = 1,400 KRW)
         */
        ItemBuilder usd(String lineTotal) {
            this.limitValue = new BigDecimal(lineTotal);
            this.taxValue = limitValue.multiply(KRW_PER_USD);
            return this;
        }

        /**
         * 행 합계 금액. 한도 통화와 세금 통화가 같은 관할
         */
        ItemBuilder amount(String lineTotal) {
            this.limitValue = new BigDecimal(lineTotal);
            this.taxValue = limitValue;
            return this;
        }

        ItemBuilder quantity(int value) {
            this.quantity = value;
            return this;
        }

        ItemBuilder recipient(long value) {
            this.recipientId = value;
            return this;
        }

        ItemBuilder sub(String value) {
            this.subcategory = value;
            return this;
        }

        ItemBuilder group(String value) {
            this.groupKey = value;
            return this;
        }

        ItemBuilder taxClass(String value) {
            this.taxClass = value;
            return this;
        }

        ItemBuilder volume(long ml) {
            this.volumeMl = valueOf(ml);
            return this;
        }

        ItemBuilder pieces(long value) {
            this.pieces = valueOf(value);
            return this;
        }

        ItemBuilder alcohol(String percent) {
            this.alcohol = new BigDecimal(percent);
            return this;
        }

        TaxableItem build() {
            return new TaxableItem(id, recipientId, category, subcategory, groupKey, taxClass, quantity, limitValue,
                taxValue, volumeMl, massGram, pieces, alcohol);
        }
    }
}
