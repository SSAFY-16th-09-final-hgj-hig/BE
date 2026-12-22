package com.segwanbiseo.server.domain.trip.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TransportMode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * 여행자 조건 저장 요청 (PUT 전체 교체). 입국 국가 외에는 모두 선택값이다.
 */
public record TripTravelerRequest(
    @Schema(description = "여행자 이름. 생략하면 회원 본인", example = "엄마")
    @Size(max = 30, message = "여행자 이름은 30자 이하여야 합니다.")
    String travelerName,

    @Schema(description = "입국 국가 (ISO 3166-1 alpha-2). 적용할 면세 관할을 정한다", example = "KR")
    @NotBlank(message = "입국 국가는 필수입니다.")
    @Pattern(regexp = "^[A-Z]{2}$", message = "국가 코드는 대문자 2자리여야 합니다.")
    String entryCountry,

    @Schema(description = "출발 국가 (입국 직전에 떠난 나라)", example = "JP")
    @Pattern(regexp = "^[A-Z]{2}$", message = "국가 코드는 대문자 2자리여야 합니다.")
    String departureCountry,

    @Schema(description = "거주 국가. 생략하면 회원 거주국", example = "KR")
    @Pattern(regexp = "^[A-Z]{2}$", message = "국가 코드는 대문자 2자리여야 합니다.")
    String residenceCountry,

    @Schema(description = "생년월일 (주류·담배 나이 판정, 입국일 기준 만 나이)", example = "1998-03-15")
    @Past(message = "생년월일은 오늘 이전이어야 합니다.")
    LocalDate birthDate,

    // 기본 설정은 받은 시각을 UTC 로 바꾸므로, 입력한 시간대를 그대로 받는다 (입국지 날짜 판단에 필요)
    @Schema(description = "출국 시각 (시간대 포함)", example = "2026-12-24T10:30:00+09:00")
    @JsonFormat(without = JsonFormat.Feature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)
    OffsetDateTime departedAt,

    @Schema(description = "입국 시각 (시간대 포함)", example = "2026-12-28T18:10:00+09:00")
    @JsonFormat(without = JsonFormat.Feature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)
    OffsetDateTime arrivedAt,

    @Schema(description = "입국 이동 수단 (AIR / SEA / LAND)", example = "AIR")
    TransportMode transportMode,

    @Schema(description = "이번 여행 전 마지막으로 면세를 받은 입국일 (미국 30일 규칙 등)", example = "2026-10-03")
    LocalDate lastExemptionDate
) {

    /**
     * 공백뿐인 이름은 본인으로 본다
     */
    public String travelerNameOrNull() {
        return travelerName == null || travelerName.isBlank() ? null : travelerName.strip();
    }
}
