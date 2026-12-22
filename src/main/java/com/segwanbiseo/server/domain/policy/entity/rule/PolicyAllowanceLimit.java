package com.segwanbiseo.server.domain.policy.entity.rule;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceUnit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.MeasureBasis;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 규칙의 한도 하나. 같은 규칙의 한도는 AND 로 묶인다. 원래 규정의 단위·값을 그대로 저장한다 (예: 3 BOTTLE, 200000 엔).
 */
@Getter
@Entity
@Table(name = "allowance_limit")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PolicyAllowanceLimit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "allowance_limit_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "allowance_rule_id", nullable = false)
    private PolicyAllowanceRule rule;

    @Column(nullable = false)
    private int sortOrder;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private AllowanceUnit unit;

    // 한도 값 (금액이면 관할의 한도 통화)
    @Column(nullable = false, precision = 19, scale = 6)
    private BigDecimal limitValue;

    // BOTTLE/OUNCE 의 기준 크기 (ml)
    @Column(precision = 19, scale = 6)
    private BigDecimal unitSize;

    @OneToMany(mappedBy = "limit", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("subcategory ASC")
    private List<PolicyLimitEquivalence> equivalences = new ArrayList<>();

    @Builder
    private PolicyAllowanceLimit(PolicyAllowanceRule rule, int sortOrder, AllowanceUnit unit,
                                 BigDecimal limitValue, BigDecimal unitSize) {
        this.rule = rule;
        this.sortOrder = sortOrder;
        this.unit = unit;
        this.limitValue = limitValue;
        this.unitSize = unitSize;
    }

    public void addEquivalence(String subcategory, MeasureBasis basis, BigDecimal factor) {
        rule.getPolicyVersion().checkEditable();
        equivalences.add(new PolicyLimitEquivalence(this, subcategory, basis, factor));
    }
}
