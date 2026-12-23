package com.segwanbiseo.server.domain.policy.entity.rule;

import com.segwanbiseo.server.domain.policy.entity.PolicyVersion;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AggregationScope;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Comparison;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Disposition;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxationMode;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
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
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 면세 한도 규칙 (엔진 AllowanceRule 과 1:1)
 */
@Getter
@Entity
@Table(name = "allowance_rule")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PolicyAllowanceRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "allowance_rule_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "policy_version_id", nullable = false)
    private PolicyVersion policyVersion;

    // 버전 안에서 입력 순서 (적용 순서 ruleOrder 가 같을 때 순서를 보존)
    @Column(nullable = false)
    private int sortOrder;

    // 결과 표시용 규칙 코드 (예: KR_LIQUOR)
    @Column(nullable = false, length = 50)
    private String code;

    // 적용 순서 (작을수록 먼저)
    @Column(nullable = false)
    private int ruleOrder;

    @Embedded
    private PolicyItemSelector selector;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private AggregationScope scope;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(10)")
    private Comparison comparison;

    // 한도 초과 시 과세 범위
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private TaxationMode mode;

    // 면세되지 않은 물품을 넘기는 곳 (NEXT_RULES 면 기본 한도로 이월)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private Disposition onExcess;

    // 조건을 만족하지 못했을 때 물품을 넘기는 곳
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private Disposition onIneligible;

    // 같은 값을 가진 규칙 중 하나만 면세에 쓴다 (없으면 NULL)
    @Column(length = 50)
    private String exclusiveGroup;

    @OneToMany(mappedBy = "rule", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<PolicyAllowanceLimit> limits = new ArrayList<>();

    @OneToMany(mappedBy = "rule", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<PolicyRuleCondition> conditions = new ArrayList<>();

    @Builder
    private PolicyAllowanceRule(PolicyVersion policyVersion, String code, int ruleOrder,
                                PolicyItemSelector selector, AggregationScope scope, Comparison comparison,
                                TaxationMode mode, Disposition onExcess, Disposition onIneligible,
                                String exclusiveGroup) {
        this.policyVersion = policyVersion;
        this.code = code;
        this.ruleOrder = ruleOrder;
        this.selector = selector;
        this.scope = scope;
        this.comparison = comparison;
        this.mode = mode;
        this.onExcess = onExcess;
        this.onIneligible = onIneligible;
        this.exclusiveGroup = exclusiveGroup;
    }

    public PolicyAllowanceLimit addLimit(PolicyAllowanceLimit.PolicyAllowanceLimitBuilder builder) {
        policyVersion.checkEditable();
        PolicyAllowanceLimit limit = builder.rule(this).sortOrder(limits.size()).build();
        limits.add(limit);
        return limit;
    }

    public PolicyRuleCondition addCondition(PolicyRuleCondition.PolicyRuleConditionBuilder builder) {
        policyVersion.checkEditable();
        PolicyRuleCondition condition = builder.rule(this).sortOrder(conditions.size()).build();
        conditions.add(condition);
        return condition;
    }

    /**
     * 버전에 추가될 때 입력 순서를 받는다
     */
    public void assignSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }
}
