package com.segwanbiseo.server.domain.policy.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 국가 -> 관할 매핑. 한 국가는 한 관할에만 속한다 (예: FR -> EU, KR -> KR).
 */
@Getter
@Entity
@Table(name = "jurisdiction_country")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class JurisdictionCountry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "jurisdiction_country_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "jurisdiction_id", nullable = false)
    private CustomsJurisdiction jurisdiction;

    // ISO 3166-1 alpha-2 국가 코드
    @Column(nullable = false, unique = true, length = 2)
    private String countryCode;

    @Builder
    private JurisdictionCountry(CustomsJurisdiction jurisdiction, String countryCode) {
        this.jurisdiction = jurisdiction;
        this.countryCode = countryCode;
    }
}
