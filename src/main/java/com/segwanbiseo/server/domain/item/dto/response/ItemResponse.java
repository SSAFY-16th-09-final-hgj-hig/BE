package com.segwanbiseo.server.domain.item.dto.response;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.item.entity.PurchaseChannel;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Builder;

@Builder
public record ItemResponse(
    @Schema(description = "품목 id", example = "1") Long itemId,
    @Schema(description = "여행 id", example = "1") Long tripId,
    @Schema(description = "수취자 id", example = "2") Long recipientId,
    @Schema(description = "수취자 이름", example = "아빠") String recipientName,
    @Schema(description = "품목명", example = "조니워커 블루") String itemName,
    @Schema(description = "카테고리", example = "LIQUOR") ItemCategory category,
    @Schema(description = "ISO 통화 코드", example = "JPY") String currency,
    @Schema(description = "원래 통화 기준 단가", example = "25000.00") BigDecimal unitPrice,
    @Schema(description = "수량", example = "1") int quantity,
    @Schema(description = "원래 통화 기준 총액 (단가 x 수량)", example = "25000.00") BigDecimal totalPrice,
    @Schema(description = "용량(ml)", example = "750.00") BigDecimal volumeMl,
    @Schema(description = "구매처", example = "DUTY_FREE") PurchaseChannel purchaseChannel,
    @Schema(description = "구매일", example = "2026-12-25") LocalDate purchaseDate,
    @Schema(description = "메모", example = "아빠 선물") String memo
) {
}
