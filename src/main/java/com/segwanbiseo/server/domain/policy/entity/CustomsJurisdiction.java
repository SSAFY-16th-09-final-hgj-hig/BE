package com.segwanbiseo.server.domain.policy.entity;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RoundingRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RoundingUnit;
import com.segwanbiseo.server.global.common.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.RoundingMode;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;

/**
 * 세관 관할 (KR, JP, EU ...). 면세 정책은 국가가 아니라 관할 단위로 정해진다 (예: FR, DE -> EU).
 */
@Getter
@Entity
@Table(name = "customs_jurisdiction")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CustomsJurisdiction extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "jurisdiction_id")
    private Long id;

    // 관할 코드 (KR, JP, EU)
    @Column(nullable = false, unique = true, length = 10)
    private String code;

    @Column(nullable = false, length = 50)
    private String name;

    // 금액 한도 통화 (ISO 4217, 예: KR 은 USD)
    @Column(nullable = false, length = 3)
    private String limitCurrency;

    // 세금 통화 (ISO 4217, 예: KR 은 KRW)
    @Column(nullable = false, length = 3)
    private String taxCurrency;

    // 최종 세액 절사 자릿수 (0 = 1 단위, -1 = 10 단위)
    @Column(nullable = false)
    private int roundingScale;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private RoundingMode roundingMode;

    // 절사를 적용하는 단위 (최종 세액 한 번 / 세금 항목마다)
    @Enumerated(EnumType.STRING)
    @ColumnDefault("'TOTAL'")
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private RoundingUnit roundingUnit;

    @Builder
    private CustomsJurisdiction(String code, String name, String limitCurrency, String taxCurrency,
                                int roundingScale, RoundingMode roundingMode, RoundingUnit roundingUnit) {
        this.code = code;
        this.name = name;
        this.limitCurrency = limitCurrency;
        this.taxCurrency = taxCurrency;
        this.roundingScale = roundingScale;
        this.roundingMode = roundingMode;
        this.roundingUnit = roundingUnit == null ? RoundingUnit.TOTAL : roundingUnit;
    }

    public RoundingRule roundingRule() {
        return new RoundingRule(roundingScale, roundingMode, roundingUnit);
    }
}
