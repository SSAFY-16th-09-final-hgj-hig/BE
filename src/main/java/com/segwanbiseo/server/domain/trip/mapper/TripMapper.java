package com.segwanbiseo.server.domain.trip.mapper;

import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.trip.dto.request.TripCreateRequest;
import com.segwanbiseo.server.domain.trip.dto.response.TripCountryResponse;
import com.segwanbiseo.server.domain.trip.dto.response.TripDetailResponse;
import com.segwanbiseo.server.domain.trip.dto.response.TripIdResponse;
import com.segwanbiseo.server.domain.trip.dto.response.TripSummaryResponse;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import com.segwanbiseo.server.domain.trip.entity.TripCountry;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class TripMapper {

    public Trip toTrip(Member member, TripCreateRequest request) {
        return Trip.builder()
            .member(member)
            .title(request.title())
            .departureDate(request.departureDate())
            .returnDate(request.returnDate())
            .memo(request.memo())
            .build();
    }

    public TripCountry toTripCountry(Trip trip, String countryCode, String countryName) {
        return TripCountry.builder()
            .trip(trip)
            .countryCode(countryCode)
            .countryName(countryName)
            .build();
    }

    public TripIdResponse toTripIdResponse(Trip trip) {
        return new TripIdResponse(trip.getId());
    }

    public TripSummaryResponse toTripSummaryResponse(Trip trip, List<TripCountry> countries, LocalDate today) {
        return TripSummaryResponse.builder()
            .tripId(trip.getId())
            .title(trip.getTitle())
            .departureDate(trip.getDepartureDate())
            .returnDate(trip.getReturnDate())
            .countries(toTripCountryResponses(countries))
            .ongoing(trip.isOngoingOn(today))
            .build();
    }

    public TripDetailResponse toTripDetailResponse(Trip trip, List<TripCountry> countries, LocalDate today) {
        return TripDetailResponse.builder()
            .tripId(trip.getId())
            .title(trip.getTitle())
            .departureDate(trip.getDepartureDate())
            .returnDate(trip.getReturnDate())
            .countries(toTripCountryResponses(countries))
            .memo(trip.getMemo())
            .ongoing(trip.isOngoingOn(today))
            .writerNickname(trip.getMember().getNickname())
            .createdAt(trip.getCreatedAt())
            .updatedAt(trip.getUpdatedAt())
            .build();
    }

    private List<TripCountryResponse> toTripCountryResponses(List<TripCountry> countries) {
        return countries.stream()
            .map(country -> new TripCountryResponse(country.getCountryCode(), country.getCountryName()))
            .toList();
    }
}
