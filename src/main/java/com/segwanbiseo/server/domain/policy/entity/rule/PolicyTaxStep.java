package com.segwanbiseo.server.domain.policy.entity.rule;

import com.segwanbiseo.server.domain.policy.entity.PolicyVersion;
import com.segwanbiseo.server.domain.policy.entity.converter.StringListConverter;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.MeasureBasis;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStepType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TierScope;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embedded;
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
import org.hibernate.annotations.ColumnDefault;

/**
 * 세금 계산 단계 (엔진 TaxStep 과 1:1). component 는 결과에 남는 세금 항목 이름이다 (CUSTOMS, LIQUOR_TAX ...).
 */
@Getter
@Entity
@Table(name = "tax_rule_step")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PolicyTaxStep {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "tax_rule_step_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "policy_version_id", nullable = false)
    private PolicyVersion policyVersion;

    @Column(nullable = false)
    private int sortOrder;

    @Column(nullable = false, length = 30)
    private String component;

    // 계산 순서 (앞 단계 결과를 기준 금액으로 쓰려면 더 뒤)
    @Column(nullable = false)
    private int stepOrder;

    @Embedded
    private PolicyItemSelector selector;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private TaxStepType type;

    // 기준 금액 = 참조 항목 합 (BASE = 과세 대상 금액)
    @Convert(converter = StringListConverter.class)
    @Column(length = 300)
    private List<String> baseRefs = List.of();

    // RATE 세율 (0.15 = 15%)
    @Column(precision = 9, scale = 6)
    private BigDecimal rate;

    // TIERED 기준 금액을 모으는 범위 (여행자 전체 누적 / 물품 1개)
    @Enumerated(EnumType.STRING)
    @ColumnDefault("'TRAVELER'")
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private TierScope tierScope;

    // PER_UNIT 단위당 금액 (세금 통화)
    @Column(precision = 19, scale = 6)
    private BigDecimal amountPerUnit;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)")
    private MeasureBasis unitBasis;

    // PER_UNIT 측정 단위 크기 (예: 리터당이면 1000)
    @Column(precision = 19, scale = 6)
    private BigDecimal perQuantity;

    // 이 세율을 쓸 수 있는 물품 1개 가격의 상한 (세금 통화). NULL 이면 상한 없음
    @Column(precision = 19, scale = 6)
    private BigDecimal maxUnitValue;

    @OneToMany(mappedBy = "step", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<PolicyTaxTier> tiers = new ArrayList<>();

    @Builder
    private PolicyTaxStep(PolicyVersion policyVersion, String component, int stepOrder, PolicyItemSelector selector,
                          TaxStepType type, List<String> baseRefs, BigDecimal rate, BigDecimal amountPerUnit,
                          MeasureBasis unitBasis, BigDecimal perQuantity, TierScope tierScope,
                          BigDecimal maxUnitValue) {
        this.policyVersion = policyVersion;
        this.component = component;
        this.stepOrder = stepOrder;
        this.selector = selector;
        this.type = type;
        this.baseRefs = baseRefs == null ? List.of() : List.copyOf(baseRefs);
        this.rate = rate;
        this.amountPerUnit = amountPerUnit;
        this.unitBasis = unitBasis;
        this.perQuantity = perQuantity;
        this.maxUnitValue = maxUnitValue;
        this.tierScope = tierScope == null ? TierScope.TRAVELER : tierScope;
    }

    public List<String> getBaseRefs() {
        return baseRefs == null ? List.of() : baseRefs;
    }

    /**
     * TIERED 구간을 순서대로 추가한다. upTo 가 null 이면 끝까지.
     */
    public void addTier(BigDecimal upTo, BigDecimal tierRate) {
        policyVersion.checkEditable();
        tiers.add(new PolicyTaxTier(this, tiers.size(), upTo, tierRate));
    }

    public void assignSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }
}
