package com.segwanbiseo.server.domain.duty.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 면세 한도 계산 규칙 (예: BASIC_LIMIT_USD = 800 USD).
 * 규칙이 바뀌면 기존 행을 수정하지 않고 적용 기간이 다른 새 행을 추가한다.
 */
@Getter
@Entity
@Table(
    name = "duty_rule",
    indexes = @Index(name = "idx_duty_rule_code_effective", columnList = "rule_code, effective_from")
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DutyRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "rule_id")
    private Long id;

    // BASIC_LIMIT_USD, LIQUOR_VOL_ML 등
    @Column(nullable = false, length = 50)
    private String ruleCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private DutyRuleCategory category;

    @Column(nullable = false, precision = 15, scale = 4)
    private BigDecimal ruleValue;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private DutyRuleUnit unit;

    private String description;

    @Column(nullable = false)
    private LocalDate effectiveFrom;

    // NULL 이면 현재 적용 중
    private LocalDate effectiveTo;

    @Builder
    private DutyRule(String ruleCode, DutyRuleCategory category, BigDecimal ruleValue, DutyRuleUnit unit,
                     String description, LocalDate effectiveFrom, LocalDate effectiveTo) {
        this.ruleCode = ruleCode;
        this.category = category;
        this.ruleValue = ruleValue;
        this.unit = unit;
        this.description = description;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
    }

    public boolean isEffectiveOn(LocalDate date) {
        return !date.isBefore(effectiveFrom) && (effectiveTo == null || !date.isAfter(effectiveTo));
    }
}
