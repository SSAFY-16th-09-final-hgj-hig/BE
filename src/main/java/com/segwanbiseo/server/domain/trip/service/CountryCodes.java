package com.segwanbiseo.server.domain.trip.service;

import java.util.Locale;
import java.util.Set;

/**
 * ISO 3166-1 alpha-2 국가 코드 확인
 */
final class CountryCodes {

    private static final Set<String> ISO_COUNTRY_CODES = Set.of(Locale.getISOCountries());

    private CountryCodes() {
    }

    static boolean isValid(String countryCode) {
        return countryCode == null || ISO_COUNTRY_CODES.contains(countryCode);
    }

    static boolean areValid(Set<String> countryCodes) {
        return ISO_COUNTRY_CODES.containsAll(countryCodes);
    }
}
