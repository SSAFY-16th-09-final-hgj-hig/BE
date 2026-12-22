package com.segwanbiseo.server.domain.trip.service;

import com.segwanbiseo.server.domain.trip.dto.request.TripTravelerRequest;
import com.segwanbiseo.server.domain.trip.dto.response.TripTravelerResponse;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import com.segwanbiseo.server.domain.trip.entity.TripCountry;
import com.segwanbiseo.server.domain.trip.entity.TripTraveler;
import com.segwanbiseo.server.domain.trip.exception.TripErrorCode;
import com.segwanbiseo.server.domain.trip.repository.TripCountryRepository;
import com.segwanbiseo.server.domain.trip.repository.TripTravelerRepository;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 여행자 조건 조회·저장. 저장 전에는 회원 정보와 여행 정보로 기본값을 만들어 보여준다.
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
        return travelerRepository.findByTripId(tripId)
            .map(traveler -> toResponse(trip, traveler))
            .orElseGet(() -> defaultResponse(trip));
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
        return toResponse(trip, traveler);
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

    private TripTravelerResponse toResponse(Trip trip, TripTraveler traveler) {
        String memberResidence = trip.getMember().getResidenceCountry();
        return TripTravelerResponse.builder()
            .tripId(trip.getId())
            .configured(true)
            .self(traveler.isSelf())
            .travelerName(traveler.getTravelerName())
            .entryCountry(traveler.getEntryCountry())
            .departureCountry(traveler.getDepartureCountry())
            .residenceCountry(traveler.getResidenceCountry())
            .effectiveResidenceCountry(
                traveler.getResidenceCountry() != null ? traveler.getResidenceCountry() : memberResidence)
            .birthDate(traveler.getBirthDate())
            .departedAt(traveler.getDepartedAt())
            .arrivedAt(traveler.getArrivedAt())
            .transportMode(traveler.getTransportMode())
            .lastExemptionDate(traveler.getLastExemptionDate())
            .build();
    }

    /**
     * 저장 전 기본값: 여행자는 회원 본인, 거주국에 입국, 방문국이 하나면 그 나라에서 출발
     */
    private TripTravelerResponse defaultResponse(Trip trip) {
        String memberResidence = trip.getMember().getResidenceCountry();
        List<TripCountry> countries = tripCountryRepository.findAllByTripIdOrderByIdAsc(trip.getId());
        return TripTravelerResponse.builder()
            .tripId(trip.getId())
            .configured(false)
            .self(true)
            .entryCountry(memberResidence)
            .departureCountry(countries.size() == 1 ? countries.getFirst().getCountryCode() : null)
            .effectiveResidenceCountry(memberResidence)
            .build();
    }
}
