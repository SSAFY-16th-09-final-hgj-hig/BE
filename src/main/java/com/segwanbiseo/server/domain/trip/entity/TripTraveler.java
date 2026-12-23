package com.segwanbiseo.server.domain.trip.entity;

import com.segwanbiseo.server.domain.tax.calculator.dto.input.TransportMode;
import com.segwanbiseo.server.global.common.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.TimeZoneStorage;
import org.hibernate.annotations.TimeZoneStorageType;

/**
 * 물품을 실제로 휴대해 입국하는 여행자의 조건 (여행 1 : 1).
 * 면세 한도는 이 여행자 기준으로 판정하고, 세액 분배는 품목의 수취자 기준으로 한다. 두 사람은 다를 수 있다.
 * 모르는 값은 비워 두며, 그 값이 필요한 규칙은 판정 불가(INDETERMINATE)로 안내한다.
 */
@Getter
@Entity
@Table(name = "trip_traveler")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TripTraveler extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "trip_traveler_id")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_id", nullable = false, unique = true)
    private Trip trip;

    // 여행자 이름 (NULL 이면 회원 본인)
    @Column(length = 30)
    private String travelerName;

    // 입국 국가 (적용 관할을 정한다)
    @Column(nullable = false, length = 2)
    private String entryCountry;

    // 출발 국가 (EU 역내·역외 등 판정)
    @Column(length = 2)
    private String departureCountry;

    // 거주 국가 (NULL 이면 회원 거주국을 쓴다)
    @Column(length = 2)
    private String residenceCountry;

    // 주류·담배 나이 판정 (입국일 기준 만 나이 또는 연 나이, 관할 정책이 정한다)
    private LocalDate birthDate;

    // 출국 시각·입국 시각. 입력한 시간대(오프셋)를 함께 저장한다
    @TimeZoneStorage(TimeZoneStorageType.COLUMN)
    private OffsetDateTime departedAt;

    @TimeZoneStorage(TimeZoneStorageType.COLUMN)
    private OffsetDateTime arrivedAt;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(10)")
    private TransportMode transportMode;

    // 마지막으로 면세를 받은 입국일 (미국 30일 규칙 등)
    private LocalDate lastExemptionDate;

    @Builder
    private TripTraveler(Trip trip, String travelerName, String entryCountry, String departureCountry,
                         String residenceCountry, LocalDate birthDate, OffsetDateTime departedAt,
                         OffsetDateTime arrivedAt, TransportMode transportMode, LocalDate lastExemptionDate) {
        this.trip = trip;
        this.travelerName = travelerName;
        this.entryCountry = entryCountry;
        this.departureCountry = departureCountry;
        this.residenceCountry = residenceCountry;
        this.birthDate = birthDate;
        this.departedAt = departedAt;
        this.arrivedAt = arrivedAt;
        this.transportMode = transportMode;
        this.lastExemptionDate = lastExemptionDate;
    }

    /**
     * PUT 전체 교체
     */
    public void update(String travelerName, String entryCountry, String departureCountry, String residenceCountry,
                       LocalDate birthDate, OffsetDateTime departedAt, OffsetDateTime arrivedAt,
                       TransportMode transportMode, LocalDate lastExemptionDate) {
        this.travelerName = travelerName;
        this.entryCountry = entryCountry;
        this.departureCountry = departureCountry;
        this.residenceCountry = residenceCountry;
        this.birthDate = birthDate;
        this.departedAt = departedAt;
        this.arrivedAt = arrivedAt;
        this.transportMode = transportMode;
        this.lastExemptionDate = lastExemptionDate;
    }

    public boolean isSelf() {
        return travelerName == null;
    }
}
