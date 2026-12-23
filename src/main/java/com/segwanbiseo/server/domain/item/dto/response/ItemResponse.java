package com.segwanbiseo.server.domain.item.dto.response;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.item.entity.ItemSubcategory;
import com.segwanbiseo.server.domain.item.entity.PurchaseChannel;
import com.segwanbiseo.server.domain.item.entity.TaxClass;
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
    @Schema(description = "단위(1개)당 용량(ml)", example = "750.00") BigDecimal volumeMl,
    @Schema(description = "세부 분류", example = "SPIRIT") ItemSubcategory subcategory,
    @Schema(description = "알코올 도수(%)", example = "40.00") BigDecimal alcoholPercent,
    @Schema(description = "단위(1개)당 중량(g)", example = "50.00") BigDecimal massGram,
    @Schema(description = "단위(1개)당 개비 수", example = "200") Integer piecesPerUnit,
    @Schema(description = "직접 지정한 동일 품목 그룹 키 (지정하지 않았으면 null)", example = "도쿄 바나나") String groupKey,
    @Schema(description = "계산에 쓰는 동일 품목 그룹 키 (지정값 또는 정규화한 품목명)", example = "도쿄 바나나")
    String effectiveGroupKey,
    @Schema(description = "세율 분류", example = "CLOTHING") TaxClass taxClass,
    @Schema(description = "구매처", example = "DUTY_FREE") PurchaseChannel purchaseChannel,
    @Schema(description = "내국물품(국산품) 여부", example = "false") boolean domesticProduct,
    @Schema(description = "구매일", example = "2026-12-25") LocalDate purchaseDate,
    @Schema(description = "메모", example = "아빠 선물") String memo
) {
}
