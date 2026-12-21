package com.segwanbiseo.server.domain.trip.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

public record TripCountryResponse(
    @Schema(description = "국가 코드", example = "JP") String countryCode,
    @Schema(description = "국가명", example = "일본") String countryName
) {
}
