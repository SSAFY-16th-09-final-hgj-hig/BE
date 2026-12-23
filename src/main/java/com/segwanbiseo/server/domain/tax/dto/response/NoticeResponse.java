package com.segwanbiseo.server.domain.tax.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record NoticeResponse(
    @Schema(description = "안내 종류", example = "MISSING_TRAVELER_INPUT") NoticeCode code,
    @Schema(description = "안내 문구", example = "여행자의 생년월일을 입력하면 정확히 계산할 수 있습니다.") String message,
    @Schema(description = "입력이 필요한 항목. 여행자 조건 API 나 품목 API 의 필드 이름", example = "[\"birthDate\"]")
    List<String> fields,
    @Schema(description = "관련 한도 규칙 코드", example = "[\"KR_LIQUOR\"]") List<String> ruleCodes,
    @Schema(description = "관련 품목 id", example = "[1]") List<Long> itemIds
) {
}
