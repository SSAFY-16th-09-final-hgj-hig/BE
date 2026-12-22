package com.segwanbiseo.server.domain.trip.service;

import com.segwanbiseo.server.domain.tax.calculator.dto.input.TransportMode;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import com.segwanbiseo.server.domain.trip.entity.TripCountry;
import com.segwanbiseo.server.domain.trip.entity.TripTraveler;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 기본값까지 채운 여행자 조건. 저장한 값이 있으면 그 값을, 없으면 회원·여행 정보로 만든 기본값을 쓴다.
 * 조회 응답과 계산 엔진 입력이 같은 값을 보도록 한 곳에서 만든다.
 *
 * @param configured                저장 여부
 * @param residenceCountry          직접 입력한 거주 국가
 * @param effectiveResidenceCountry 계산에 쓰는 거주 국가 (입력값 또는 회원 거주국)
 */
record TravelerProfile(
    boolean configured,
    String travelerName,
    String entryCountry,
    String departureCountry,
    String residenceCountry,
    String effectiveResidenceCountry,
    LocalDate birthDate,
    OffsetDateTime departedAt,
    OffsetDateTime arrivedAt,
    TransportMode transportMode,
    LocalDate lastExemptionDate
) {

    static TravelerProfile of(Trip trip, TripTraveler traveler) {
        String memberResidence = trip.getMember().getResidenceCountry();
        return new TravelerProfile(true, traveler.getTravelerName(), traveler.getEntryCountry(),
            traveler.getDepartureCountry(), traveler.getResidenceCountry(),
            traveler.getResidenceCountry() != null ? traveler.getResidenceCountry() : memberResidence,
            traveler.getBirthDate(), traveler.getDepartedAt(), traveler.getArrivedAt(), traveler.getTransportMode(),
            traveler.getLastExemptionDate());
    }

    /**
     * 저장 전 기본값: 여행자는 회원 본인, 거주국에 입국, 방문국이 하나면 그 나라에서 출발
     */
    static TravelerProfile defaults(Trip trip, List<TripCountry> countries) {
        String memberResidence = trip.getMember().getResidenceCountry();
        String departure = countries.size() == 1 ? countries.getFirst().getCountryCode() : null;
        return new TravelerProfile(false, null, memberResidence, departure, null, memberResidence,
            null, null, null, null, null);
    }

    boolean self() {
        return travelerName == null;
    }
}
