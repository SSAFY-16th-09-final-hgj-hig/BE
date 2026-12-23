package com.segwanbiseo.server.domain.trip.service;

import com.segwanbiseo.server.domain.tax.calculator.dto.input.TravelerConditions;
import com.segwanbiseo.server.domain.trip.dto.request.TripTravelerRequest;
import com.segwanbiseo.server.domain.trip.dto.response.TripTravelerResponse;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import com.segwanbiseo.server.domain.trip.entity.TripTraveler;
import com.segwanbiseo.server.domain.trip.exception.TripErrorCode;
import com.segwanbiseo.server.domain.trip.repository.TripCountryRepository;
import com.segwanbiseo.server.domain.trip.repository.TripTravelerRepository;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 여행자 조건 조회·저장과 계산 엔진 입력 변환. 저장 전에는 회원 정보와 여행 정보로 기본값을 만든다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TripTravelerService {

    private final TripReader tripReader;
    private final TripTravelerRepository travelerRepository;
    private final TripCountryRepository tripCountryRepository;

    public TripTravelerResponse getTraveler(Long memberId, Long tripId) {
        Trip trip = tripReader.getMyTrip(memberId, tripId);
        return toResponse(trip, profileOf(trip));
    }

    /**
     * 처음이면 만들고, 있으면 전체 교체한다
     */
    @Transactional
    public TripTravelerResponse saveTraveler(Long memberId, Long tripId, TripTravelerRequest request) {
        Trip trip = tripReader.getMyTrip(memberId, tripId);
        validate(trip, request);
        Optional<TripTraveler> existing = travelerRepository.findByTripId(tripId);
        TripTraveler traveler;
        if (existing.isPresent()) {
            traveler = existing.get();
            traveler.update(request.travelerNameOrNull(), request.entryCountry(), request.departureCountry(),
                request.residenceCountry(), request.birthDate(), request.departedAt(), request.arrivedAt(),
                request.transportMode(), request.lastExemptionDate());
        } else {
            traveler = travelerRepository.save(TripTraveler.builder()
                .trip(trip)
                .travelerName(request.travelerNameOrNull())
                .entryCountry(request.entryCountry())
                .departureCountry(request.departureCountry())
                .residenceCountry(request.residenceCountry())
                .birthDate(request.birthDate())
                .departedAt(request.departedAt())
                .arrivedAt(request.arrivedAt())
                .transportMode(request.transportMode())
                .lastExemptionDate(request.lastExemptionDate())
                .build());
        }
        return toResponse(trip, TravelerProfile.of(trip, traveler));
    }

    private void validate(Trip trip, TripTravelerRequest request) {
        boolean validCountries = Stream.of(request.entryCountry(), request.departureCountry(),
            request.residenceCountry()).allMatch(CountryCodes::isValid);
        if (!validCountries) {
            throw new GeneralException(TripErrorCode.INVALID_COUNTRY_CODE);
        }
        if (request.departedAt() != null && request.arrivedAt() != null
            && !request.arrivedAt().isAfter(request.departedAt())) {
            throw new GeneralException(TripErrorCode.INVALID_TRAVEL_TIMES);
        }
        if (request.lastExemptionDate() != null && request.lastExemptionDate().isAfter(trip.getDepartureDate())) {
            throw new GeneralException(TripErrorCode.INVALID_LAST_EXEMPTION_DATE);
        }
    }

    /**
     * 계산 엔진 입력. 저장하지 않았으면 기본값으로 만든다.
     */
    public TravelerConditions getConditions(Long memberId, Long tripId) {
        return getEntry(memberId, tripId).conditions();
    }

    /**
     * 입국 1건: 계산 엔진 입력과 정책·환율의 기준일
     */
    public TripEntry getEntry(Long memberId, Long tripId) {
        Trip trip = tripReader.getMyTrip(memberId, tripId);
        TravelerProfile profile = profileOf(trip);
        return new TripEntry(trip, TravelerConditionsFactory.create(trip, profile),
            TravelerConditionsFactory.entryDate(trip, profile));
    }

    private TravelerProfile profileOf(Trip trip) {
        return travelerRepository.findByTripId(trip.getId())
            .map(traveler -> TravelerProfile.of(trip, traveler))
            .orElseGet(() -> TravelerProfile.defaults(trip,
                tripCountryRepository.findAllByTripIdOrderByIdAsc(trip.getId())));
    }

    private TripTravelerResponse toResponse(Trip trip, TravelerProfile profile) {
        return TripTravelerResponse.builder()
            .tripId(trip.getId())
            .configured(profile.configured())
            .self(profile.self())
            .travelerName(profile.travelerName())
            .entryCountry(profile.entryCountry())
            .departureCountry(profile.departureCountry())
            .residenceCountry(profile.residenceCountry())
            .effectiveResidenceCountry(profile.effectiveResidenceCountry())
            .birthDate(profile.birthDate())
            .departedAt(profile.departedAt())
            .arrivedAt(profile.arrivedAt())
            .transportMode(profile.transportMode())
            .lastExemptionDate(profile.lastExemptionDate())
            .build();
    }
}
