package com.segwanbiseo.server.domain.trip.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Builder;

/**
 * 여행 상세 응답. (한도 집계·세액 요약·품목 목록은 해당 기능 구현 후 추가)
 */
@Builder
public record TripDetailResponse(
    @Schema(description = "여행 ID", example = "1") Long tripId,
    @Schema(description = "여행명", example = "도쿄 겨울 여행") String title,
    @Schema(description = "출국일", example = "2026-12-24") LocalDate departureDate,
    @Schema(description = "귀국일", example = "2026-12-28") LocalDate returnDate,
    @Schema(description = "방문 국가 목록") List<TripCountryResponse> countries,
    @Schema(description = "메모", example = "면세점에서 위스키 구매 예정") String memo,
    @Schema(description = "진행 중 여부", example = "true") boolean ongoing,
    @Schema(description = "작성자 닉네임", example = "인규") String writerNickname,
    @Schema(description = "생성 시각", example = "2026-12-21T12:00:00") LocalDateTime createdAt,
    @Schema(description = "수정 시각", example = "2026-12-21T12:30:00") LocalDateTime updatedAt
) {
}
