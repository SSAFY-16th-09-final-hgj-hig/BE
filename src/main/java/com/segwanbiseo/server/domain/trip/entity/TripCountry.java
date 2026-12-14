package com.segwanbiseo.server.domain.trip.entity;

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
 * 여행에서 방문하는 국가 (여행 1 : N 국가)
 */
@Getter
@Entity
@Table(name = "trip_country")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TripCountry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "trip_country_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    // ISO 국가 코드 (예: JP)
    @Column(nullable = false, length = 2)
    private String countryCode;

    @Column(nullable = false, length = 50)
    private String countryName;

    @Builder
    private TripCountry(Trip trip, String countryCode, String countryName) {
        this.trip = trip;
        this.countryCode = countryCode;
        this.countryName = countryName;
    }
}
