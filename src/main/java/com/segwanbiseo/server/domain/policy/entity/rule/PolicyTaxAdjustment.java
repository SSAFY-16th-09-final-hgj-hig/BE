package com.segwanbiseo.server.domain.policy.entity.rule;

import com.segwanbiseo.server.domain.policy.entity.PolicyVersion;
import com.segwanbiseo.server.domain.policy.entity.converter.DeclarationScenarioSetConverter;
import com.segwanbiseo.server.domain.policy.entity.converter.StringListConverter;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AdjustmentStage;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AdjustmentType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeclarationScenario;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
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
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;

/**
 * 신고 상황별 세금 조정 (자진신고 감면, 미신고 가산세, 최저한 면제 등. 엔진 TaxAdjustment 와 1:1)
 */
@Getter
@Entity
@Table(name = "tax_adjustment")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PolicyTaxAdjustment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "tax_adjustment_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "policy_version_id", nullable = false)
    private PolicyVersion policyVersion;

    @Column(nullable = false)
    private int sortOrder;

    @Column(nullable = false, length = 50)
    private String code;

    @Column(nullable = false)
    private int adjustmentOrder;

    @Convert(converter = DeclarationScenarioSetConverter.class)
    @Column(length = 100)
    private Set<DeclarationScenario> scenarios = Set.of();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private AdjustmentType type;

    // 기준 = 참조 세금 항목 합 (TOTAL = 모든 항목)
    @Convert(converter = StringListConverter.class)
    @Column(length = 300)
    private List<String> baseRefs = List.of();

    @Column(precision = 9, scale = 6)
    private BigDecimal rate;

    // 조정 금액 상한 (세금 통화)
    @Column(precision = 19, scale = 6)
    private BigDecimal cap;

    // WAIVE_BELOW 기준 금액 (세금 통화)
    @Column(precision = 19, scale = 6)
    private BigDecimal threshold;

    // 적용 시점 (모든 세금 계산 후 / 다음 세금 계산 전)
    @Enumerated(EnumType.STRING)
    @ColumnDefault("'AFTER_TAXES'")
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private AdjustmentStage adjustmentStage;

    @Builder
    private PolicyTaxAdjustment(PolicyVersion policyVersion, String code, int adjustmentOrder,
                                Set<DeclarationScenario> scenarios, AdjustmentType type, List<String> baseRefs,
                                BigDecimal rate, BigDecimal cap, BigDecimal threshold,
                                AdjustmentStage adjustmentStage) {
        this.policyVersion = policyVersion;
        this.code = code;
        this.adjustmentOrder = adjustmentOrder;
        this.scenarios = scenarios == null ? Set.of() : Set.copyOf(scenarios);
        this.type = type;
        this.baseRefs = baseRefs == null ? List.of() : List.copyOf(baseRefs);
        this.rate = rate;
        this.cap = cap;
        this.threshold = threshold;
        this.adjustmentStage = adjustmentStage == null ? AdjustmentStage.AFTER_TAXES : adjustmentStage;
    }

    public Set<DeclarationScenario> getScenarios() {
        return scenarios == null ? Set.of() : scenarios;
    }

    public List<String> getBaseRefs() {
        return baseRefs == null ? List.of() : baseRefs;
    }

    public void assignSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }
}
