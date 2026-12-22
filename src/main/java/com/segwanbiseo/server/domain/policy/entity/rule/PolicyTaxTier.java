package com.segwanbiseo.server.domain.policy.entity.rule;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 구간 세율의 한 구간. 누적 기준 금액 upTo 까지 rate 를 적용한다 (upTo 가 NULL 이면 끝까지).
 */
@Getter
@Entity
@Table(name = "tax_rule_step_tier")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PolicyTaxTier {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "tier_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tax_rule_step_id", nullable = false)
    private PolicyTaxStep step;

    @Column(nullable = false)
    private int sortOrder;

    @Column(precision = 19, scale = 6)
    private BigDecimal upTo;

    @Column(nullable = false, precision = 9, scale = 6)
    private BigDecimal rate;

    PolicyTaxTier(PolicyTaxStep step, int sortOrder, BigDecimal upTo, BigDecimal rate) {
        this.step = step;
        this.sortOrder = sortOrder;
        this.upTo = upTo;
        this.rate = rate;
    }
}
