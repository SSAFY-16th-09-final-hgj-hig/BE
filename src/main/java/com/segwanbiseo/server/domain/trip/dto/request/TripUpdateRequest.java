package com.segwanbiseo.server.domain.trip.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/**
 * 여행 수정 요청 (PUT: 전체 값을 교체한다)
 */
public record TripUpdateRequest(

    @Schema(description = "여행명", example = "도쿄 겨울 여행")
    @NotBlank(message = "여행명은 필수입니다.")
    @Size(max = 30, message = "여행명은 30자 이하여야 합니다.")
    String title,

    @Schema(description = "출국일", example = "2026-12-24")
    @NotNull(message = "출국일은 필수입니다.")
    LocalDate departureDate,

    @Schema(description = "귀국일 (과세환율 기준일)", example = "2026-12-28")
    @NotNull(message = "귀국일은 필수입니다.")
    LocalDate returnDate,

    @Schema(description = "방문 국가 코드 목록 (ISO 3166-1 alpha-2)", example = "[\"JP\"]")
    @NotEmpty(message = "방문 국가는 1개 이상이어야 합니다.")
    List<@NotBlank(message = "국가 코드는 필수입니다.")
        @Pattern(regexp = "^[A-Z]{2}$", message = "국가 코드는 대문자 2자리여야 합니다.") String> countryCodes,

    @Schema(description = "메모", example = "면세점에서 위스키 구매 예정")
    @Size(max = 500, message = "메모는 500자 이하여야 합니다.")
    String memo
) {
}
