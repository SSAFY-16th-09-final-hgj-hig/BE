package com.segwanbiseo.server.domain.receipt.dto.response;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import lombok.Builder;

@Builder
public record ReceiptDraftItemResponse(
    @Schema(description = "임시 품목 id", example = "1") Long draftItemId,
    @Schema(description = "상품명 원문", example = "山崎 12年") String itemName,
    @Schema(description = "추천 카테고리 (알 수 없으면 null)", example = "LIQUOR") ItemCategory suggestedCategory,
    @Schema(description = "원래 통화 기준 단가 (읽지 못하면 null)", example = "15000.00") BigDecimal unitPrice,
    @Schema(description = "수량 (읽지 못하면 null)", example = "1") Integer quantity,
    @Schema(description = "1개당 용량 ml (술·향수만)", example = "700.00") BigDecimal volumeMl,
    @Schema(description = "사용자 확인이 필요하면 true", example = "false") boolean lowConfidence
) {
}
