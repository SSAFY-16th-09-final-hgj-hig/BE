package com.segwanbiseo.server.domain.trip.service;

import com.segwanbiseo.server.domain.tax.calculator.dto.input.TravelerConditions;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;

/**
 * 여행자 조건(사람이 입력한 값) -> 계산 엔진 입력(TravelerConditions, 판정에 바로 쓰는 숫자).
 * 모르는 값은 null 로 넘기고, 엔진이 그 값이 필요한 규칙을 판정 불가와 "필요한 입력"으로 안내한다.
 */
final class TravelerConditionsFactory {

    private TravelerConditionsFactory() {
    }

    static TravelerConditions create(Trip trip, TravelerProfile profile) {
        LocalDate entryDate = entryDate(trip, profile);
        StayHours stay = StayHours.of(trip.getDepartureDate(), trip.getReturnDate(),
            profile.departedAt(), profile.arrivedAt());
        return new TravelerConditions(
            ageOn(profile.birthDate(), entryDate),
            yearAgeOn(profile.birthDate(), entryDate),
            profile.effectiveResidenceCountry(),
            profile.entryCountry(),
            profile.departureCountry(),
            stay.min(),
            stay.max(),
            profile.transportMode(),
            daysSince(profile.lastExemptionDate(), entryDate));
    }

    /**
     * 나이·경과 일수의 기준일: 입국 시각을 알면 입국지 날짜, 모르면 귀국일
     */
    static LocalDate entryDate(Trip trip, TravelerProfile profile) {
        return profile.arrivedAt() != null ? profile.arrivedAt().toLocalDate() : trip.getReturnDate();
    }

    /**
     * 입국일 기준 만 나이 (생일 당일부터 한 살 더)
     */
    private static Integer ageOn(LocalDate birthDate, LocalDate date) {
        return birthDate == null ? null : Period.between(birthDate, date).getYears();
    }

    /**
     * 연 나이 (입국 연도 - 출생 연도). 한국 주류·담배처럼 "19세가 되는 해의 1월 1일"부터 성인으로 보는 규칙에 쓴다.
     */
    private static Integer yearAgeOn(LocalDate birthDate, LocalDate date) {
        return birthDate == null ? null : date.getYear() - birthDate.getYear();
    }

    private static Integer daysSince(LocalDate lastExemptionDate, LocalDate date) {
        return lastExemptionDate == null ? null : (int) ChronoUnit.DAYS.between(lastExemptionDate, date);
    }
}
