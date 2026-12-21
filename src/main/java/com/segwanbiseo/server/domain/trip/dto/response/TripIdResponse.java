package com.segwanbiseo.server.domain.trip.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

public record TripIdResponse(
    @Schema(description = "여행 ID", example = "1") Long tripId
) {
}
