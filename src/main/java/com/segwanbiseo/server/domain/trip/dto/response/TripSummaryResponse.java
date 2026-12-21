package com.segwanbiseo.server.domain.trip.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;
import lombok.Builder;

/**
 * 여행 목록 카드용 응답. (한도 사용률·품목 수는 세액 엔진 구현 후 추가)
 */
@Builder
public record TripSummaryResponse(
    @Schema(description = "여행 ID", example = "1") Long tripId,
    @Schema(description = "여행명", example = "도쿄 겨울 여행") String title,
    @Schema(description = "출국일", example = "2026-12-24") LocalDate departureDate,
    @Schema(description = "귀국일", example = "2026-12-28") LocalDate returnDate,
    @Schema(description = "방문 국가 목록") List<TripCountryResponse> countries,
    @Schema(description = "진행 중 여부 (귀국일이 오늘 이후 또는 당일)", example = "true") boolean ongoing
) {
}
