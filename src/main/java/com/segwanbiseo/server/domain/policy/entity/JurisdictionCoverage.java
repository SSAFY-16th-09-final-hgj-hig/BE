package com.segwanbiseo.server.domain.policy.entity;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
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
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 관할×카테고리별 지원 수준. 행이 없으면 미지원으로 본다.
 */
@Getter
@Entity
@Table(
    name = "jurisdiction_coverage",
    uniqueConstraints = @UniqueConstraint(name = "uk_coverage_jurisdiction_category",
        columnNames = {"jurisdiction_id", "category"})
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class JurisdictionCoverage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "jurisdiction_coverage_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "jurisdiction_id", nullable = false)
    private CustomsJurisdiction jurisdiction;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private ItemCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private CoverageLevel level;

    @Builder
    private JurisdictionCoverage(CustomsJurisdiction jurisdiction, ItemCategory category, CoverageLevel level) {
        this.jurisdiction = jurisdiction;
        this.category = category;
        this.level = level;
    }

    public void changeLevel(CoverageLevel level) {
        this.level = level;
    }
}
