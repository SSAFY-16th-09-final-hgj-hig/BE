package com.segwanbiseo.server.domain.trip.service;

import com.segwanbiseo.server.domain.item.entity.PurchaseItem;
import com.segwanbiseo.server.domain.item.repository.PurchaseItemRepository;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import com.segwanbiseo.server.domain.receipt.entity.Receipt;
import com.segwanbiseo.server.domain.receipt.repository.ReceiptRepository;
import com.segwanbiseo.server.domain.trip.dto.request.TripCreateRequest;
import com.segwanbiseo.server.domain.trip.dto.request.TripStatusFilter;
import com.segwanbiseo.server.domain.trip.dto.request.TripUpdateRequest;
import com.segwanbiseo.server.domain.trip.dto.response.TripDetailResponse;
import com.segwanbiseo.server.domain.trip.dto.response.TripIdResponse;
import com.segwanbiseo.server.domain.trip.dto.response.TripSummaryResponse;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import com.segwanbiseo.server.domain.trip.entity.TripCountry;
import com.segwanbiseo.server.domain.trip.exception.TripErrorCode;
import com.segwanbiseo.server.domain.trip.mapper.TripMapper;
import com.segwanbiseo.server.domain.trip.repository.TripCountryRepository;
import com.segwanbiseo.server.domain.trip.repository.TripRepository;
import com.segwanbiseo.server.global.common.response.PageResponse;
import com.segwanbiseo.server.global.exception.ErrorCode;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TripServiceImpl implements TripService {

    private final TripRepository tripRepository;
    private final TripReader tripReader;
    private final TripCountryRepository tripCountryRepository;
    private final PurchaseItemRepository purchaseItemRepository;
    private final MemberRepository memberRepository;
    private final ReceiptRepository receiptRepository;
    private final TripMapper tripMapper;

    @Override
    @Transactional
    public TripIdResponse createTrip(Long memberId, TripCreateRequest request) {
        validatePeriod(request.departureDate(), request.returnDate());
        Set<String> countryCodes = validateCountryCodes(request.countryCodes());

        Member member = memberRepository.findById(memberId)
            .orElseThrow(() -> new GeneralException(ErrorCode.RESOURCE_NOT_FOUND));
        Trip trip = tripRepository.save(tripMapper.toTrip(member, request));
        saveCountries(trip, countryCodes);

        return tripMapper.toTripIdResponse(trip);
    }

    @Override
    public PageResponse<TripSummaryResponse> getTrips(Long memberId, TripStatusFilter status, int page, int size) {
        LocalDate today = LocalDate.now();
        PageRequest pageRequest = PageRequest.of(page, size,
            Sort.by(Sort.Order.desc("departureDate"), Sort.Order.desc("id")));

        Page<Trip> trips = switch (status) {
            case ALL -> tripRepository.findAllByMemberIdAndDeletedAtIsNull(memberId, pageRequest);
            case ONGOING -> tripRepository
                .findAllByMemberIdAndDeletedAtIsNullAndReturnDateGreaterThanEqual(memberId, today, pageRequest);
            case PAST -> tripRepository
                .findAllByMemberIdAndDeletedAtIsNullAndReturnDateLessThan(memberId, today, pageRequest);
        };

        // 페이지에 담긴 여행들의 방문 국가를 한 번에 가져와 여행별로 나눈다
        Map<Long, List<TripCountry>> countriesByTrip = trips.isEmpty() ? Map.of()
            : tripCountryRepository.findAllByTripIdInOrderByIdAsc(trips.map(Trip::getId).toList()).stream()
                .collect(Collectors.groupingBy(country -> country.getTrip().getId()));

        return PageResponse.of(trips, trip -> tripMapper.toTripSummaryResponse(
            trip, countriesByTrip.getOrDefault(trip.getId(), List.of()), today));
    }

    @Override
    public TripDetailResponse getTrip(Long memberId, Long tripId) {
        Trip trip = tripReader.getMyTrip(memberId, tripId);
        List<TripCountry> countries = tripCountryRepository.findAllByTripIdOrderByIdAsc(tripId);
        return tripMapper.toTripDetailResponse(trip, countries, LocalDate.now());
    }

    @Override
    @Transactional
    public TripIdResponse updateTrip(Long memberId, Long tripId, TripUpdateRequest request) {
        Trip trip = tripReader.getMyTrip(memberId, tripId);
        validatePeriod(request.departureDate(), request.returnDate());
        Set<String> countryCodes = validateCountryCodes(request.countryCodes());

        trip.update(request.title(), request.departureDate(), request.returnDate(), request.memo());

        // 방문 국가는 요청 목록으로 통째로 교체한다
        tripCountryRepository.deleteAllByTripId(tripId);
        saveCountries(trip, countryCodes);

        return tripMapper.toTripIdResponse(trip);
    }

    @Override
    @Transactional
    public void deleteTrip(Long memberId, Long tripId) {
        Trip trip = tripReader.getMyTrip(memberId, tripId);
        trip.delete();
        // 하위 구매 품목과 영수증도 함께 soft delete
        purchaseItemRepository.findAllByTripIdAndDeletedAtIsNull(tripId)
            .forEach(PurchaseItem::delete);
        receiptRepository.findAllByTripIdAndDeletedAtIsNullOrderByIdDesc(tripId)
            .forEach(Receipt::delete);
    }

    private void validatePeriod(LocalDate departureDate, LocalDate returnDate) {
        if (returnDate.isBefore(departureDate)) {
            throw new GeneralException(TripErrorCode.INVALID_TRIP_PERIOD);
        }
    }

    /**
     * ISO 국가 코드인지 확인하고, 중복은 입력 순서를 유지한 채 제거한다.
     */
    private Set<String> validateCountryCodes(List<String> countryCodes) {
        Set<String> uniqueCodes = new LinkedHashSet<>(countryCodes);
        if (!CountryCodes.areValid(uniqueCodes)) {
            throw new GeneralException(TripErrorCode.INVALID_COUNTRY_CODE);
        }
        return uniqueCodes;
    }

    private void saveCountries(Trip trip, Set<String> countryCodes) {
        List<TripCountry> countries = countryCodes.stream()
            .map(code -> tripMapper.toTripCountry(trip, code, toKoreanCountryName(code)))
            .toList();
        tripCountryRepository.saveAll(countries);
    }

    private String toKoreanCountryName(String countryCode) {
        return Locale.of("", countryCode).getDisplayCountry(Locale.KOREAN);
    }
}
