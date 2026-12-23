package com.segwanbiseo.server.domain.tax.dto.response;

import com.segwanbiseo.server.domain.policy.entity.source.SourceType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

public record PolicyResponse(
    @Schema(description = "정책 버전 번호", example = "1") int versionNo,
    @Schema(description = "시행 시작일", example = "2026-04-24") LocalDate effectiveFrom,
    @Schema(description = "시행 종료일 (정해지지 않았으면 null)", example = "2026-12-31") LocalDate effectiveTo,
    @Schema(description = "원문과 대조한 날", example = "2026-12-23") LocalDate verifiedOn,
    @Schema(description = "근거 출처") List<SourceResponse> sources
) {

    public record SourceResponse(
        @Schema(description = "출처 종류", example = "OFFICIAL") SourceType type,
        @Schema(description = "제목", example = "관세법 시행규칙") String title,
        @Schema(description = "주소", example = "https://www.law.go.kr/법령/관세법시행규칙") String url,
        @Schema(description = "근거 조문", example = "제48조제2항") String citation,
        @Schema(description = "저작자 표시 문구") String attribution
    ) {
    }
}
