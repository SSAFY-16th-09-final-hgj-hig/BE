package com.segwanbiseo.server.domain.policy.entity.rule;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.MeasureBasis;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 환산 단위 한도에서 세부 분류 하나의 환산 기준 (예: 시가 1개비 = 4 단위)
 */
@Getter
@Entity
@Table(
    name = "allowance_limit_equivalence",
    uniqueConstraints = @UniqueConstraint(name = "uk_equivalence_limit_subcategory",
        columnNames = {"allowance_limit_id", "subcategory"})
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PolicyLimitEquivalence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "equivalence_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "allowance_limit_id", nullable = false)
    private PolicyAllowanceLimit limit;

    @Column(nullable = false, length = 30)
    private String subcategory;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private MeasureBasis basis;

    @Column(nullable = false, precision = 19, scale = 6)
    private BigDecimal factor;

    PolicyLimitEquivalence(PolicyAllowanceLimit limit, String subcategory, MeasureBasis basis, BigDecimal factor) {
        this.limit = limit;
        this.subcategory = subcategory;
        this.basis = basis;
        this.factor = factor;
    }
}
