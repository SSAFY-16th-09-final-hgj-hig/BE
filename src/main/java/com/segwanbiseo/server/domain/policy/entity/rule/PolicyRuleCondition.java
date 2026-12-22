package com.segwanbiseo.server.domain.policy.entity.rule;

import com.segwanbiseo.server.domain.policy.entity.converter.StringSetConverter;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ConditionType;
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
import java.util.Set;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 규칙 적용 조건 (최소 나이, 거주 여부, 체류 시간, 이동 수단 등). 한 규칙의 조건은 모두 만족해야 한다.
 */
@Getter
@Entity
@Table(name = "allowance_rule_condition")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PolicyRuleCondition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "condition_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "allowance_rule_id", nullable = false)
    private PolicyAllowanceRule rule;

    @Column(nullable = false)
    private int sortOrder;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(40)")
    private ConditionType type;

    // 숫자 조건 값 (나이, 시간, 일수)
    @Column(precision = 19, scale = 6)
    private BigDecimal conditionNumber;

    // 목록 조건 값 (이동 수단, 국가 코드)
    @Convert(converter = StringSetConverter.class)
    @Column(length = 1000)
    private Set<String> conditionValues = Set.of();

    @Builder
    private PolicyRuleCondition(PolicyAllowanceRule rule, int sortOrder, ConditionType type,
                                BigDecimal conditionNumber, Set<String> conditionValues) {
        this.rule = rule;
        this.sortOrder = sortOrder;
        this.type = type;
        this.conditionNumber = conditionNumber;
        this.conditionValues = conditionValues == null ? Set.of() : Set.copyOf(conditionValues);
    }

    public Set<String> getConditionValues() {
        return conditionValues == null ? Set.of() : conditionValues;
    }
}
