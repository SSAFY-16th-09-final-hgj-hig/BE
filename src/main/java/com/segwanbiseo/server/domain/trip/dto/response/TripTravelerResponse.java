package com.segwanbiseo.server.domain.trip.dto.response;

import com.segwanbiseo.server.domain.tax.calculator.dto.input.TransportMode;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.Builder;

@Builder
public record TripTravelerResponse(
    @Schema(description = "여행 id", example = "1") Long tripId,
    @Schema(description = "저장 여부. false 면 아직 입력하지 않아 기본값을 보여준다", example = "true") boolean configured,
    @Schema(description = "회원 본인이 여행자인지", example = "true") boolean self,
    @Schema(description = "여행자 이름 (본인이면 null)", example = "엄마") String travelerName,
    @Schema(description = "입국 국가", example = "KR") String entryCountry,
    @Schema(description = "출발 국가", example = "JP") String departureCountry,
    @Schema(description = "직접 입력한 거주 국가 (생략했으면 null)", example = "KR") String residenceCountry,
    @Schema(description = "계산에 쓰는 거주 국가 (입력값 또는 회원 거주국)", example = "KR")
    String effectiveResidenceCountry,
    @Schema(description = "생년월일", example = "1998-03-15") LocalDate birthDate,
    @Schema(description = "출국 시각", example = "2026-12-24T10:30:00+09:00") OffsetDateTime departedAt,
    @Schema(description = "입국 시각", example = "2026-12-28T18:10:00+09:00") OffsetDateTime arrivedAt,
    @Schema(description = "입국 이동 수단", example = "AIR") TransportMode transportMode,
    @Schema(description = "마지막 면세 입국일", example = "2026-10-03") LocalDate lastExemptionDate
) {
}
