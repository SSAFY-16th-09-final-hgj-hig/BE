package com.segwanbiseo.server.domain.tax.dto.response;

import com.segwanbiseo.server.domain.exchange.dto.response.ExchangeRateResponse;
import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.policy.entity.CoverageLevel;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 세 API 가 공통으로 주는 계산 근거
 */
public record CalculationBasisResponse(
    @Schema(description = "계산 가능 여부", example = "AVAILABLE") CalculationStatus status,
    @Schema(description = "결과를 확정할 수 있는지. false 면 notices 와 excludedItems 를 함께 보여줘야 한다", example = "true")
    boolean confirmed,
    @Schema(description = "입국 국가", example = "KR") String entryCountry,
    @Schema(description = "입국일 (정책·환율 기준일)", example = "2026-12-28") LocalDate entryDate,
    @Schema(description = "세관 관할 (등록되지 않았으면 null)") JurisdictionResponse jurisdiction,
    @Schema(description = "카테고리별 지원 수준") Map<ItemCategory, CoverageLevel> coverages,
    @Schema(description = "계산에 쓴 정책 (없으면 null)") PolicyResponse policy,
    @Schema(description = "환산에 쓴 환율") List<ExchangeRateResponse> exchangeRates,
    @Schema(description = "계산에서 뺀 품목. 합계에 들어 있지 않다") List<ExcludedItemResponse> excludedItems,
    @Schema(description = "안내 사항") List<NoticeResponse> notices,
    @Schema(description = "참고용 고지") String disclaimer
) {

    public record JurisdictionResponse(
        @Schema(description = "관할 코드", example = "KR") String code,
        @Schema(description = "관할 이름", example = "대한민국") String name,
        @Schema(description = "한도 통화", example = "USD") String limitCurrency,
        @Schema(description = "세금 통화", example = "KRW") String taxCurrency
    ) {
    }
}
