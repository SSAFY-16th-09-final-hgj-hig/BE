package com.segwanbiseo.server.domain.trip.service;

import com.segwanbiseo.server.domain.tax.calculator.dto.input.TravelerConditions;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import java.time.LocalDate;

/**
 * 여행의 입국 1건
 *
 * @param entryDate 입국일 (입국 시각을 알면 입국지 날짜, 모르면 귀국일). 정책과 환율의 기준일이다
 */
public record TripEntry(Trip trip, TravelerConditions conditions, LocalDate entryDate) {
}
