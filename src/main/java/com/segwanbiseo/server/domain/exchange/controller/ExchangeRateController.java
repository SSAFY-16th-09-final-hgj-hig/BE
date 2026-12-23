package com.segwanbiseo.server.domain.exchange.controller;

import com.segwanbiseo.server.domain.exchange.dto.response.ExchangeRateResponse;
import com.segwanbiseo.server.domain.exchange.service.ExchangeRateService;
import com.segwanbiseo.server.global.common.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "환율 API", description = "세관 환율 조회 (C1)")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/exchange-rates")
public class ExchangeRateController {

    private static final String CURRENCY_PATTERN = "^[A-Z]{3}$";
    private static final String COUNTRY_PATTERN = "^[A-Z]{2,10}$";

    private final ExchangeRateService exchangeRateService;

    @Operation(summary = "기준일 환율 조회 API",
        description = "관할을 지정하면 그 관할의 세관 공식 환율을 우선 쓰고, 없으면 다른 출처로 환산해 참고용으로 표시한다. "
            + "기준일 환율이 없으면 직전 유효 환율로 대체한다.")
    @GetMapping
    public ApiResponse<ExchangeRateResponse> getRate(
        @Parameter(description = "환산할 통화", example = "JPY")
        @RequestParam("from") @Pattern(regexp = CURRENCY_PATTERN, message = "통화는 대문자 3자리여야 합니다.") String from,
        @Parameter(description = "환산 결과 통화", example = "KRW")
        @RequestParam("to") @Pattern(regexp = CURRENCY_PATTERN, message = "통화는 대문자 3자리여야 합니다.") String to,
        @Parameter(description = "기준일 (보통 귀국일). 생략하면 오늘", example = "2026-12-28")
        @RequestParam(name = "date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
        @Parameter(description = "계산 관할 코드 (예: KR, JP, EU)", example = "KR")
        @RequestParam(name = "jurisdiction", required = false)
        @Pattern(regexp = COUNTRY_PATTERN, message = "관할 코드는 대문자여야 합니다.") String jurisdiction
    ) {
        LocalDate baseDate = date == null ? LocalDate.now() : date;
        return ApiResponse.success(
            ExchangeRateResponse.from(exchangeRateService.quote(from, to, baseDate, jurisdiction)));
    }
}
