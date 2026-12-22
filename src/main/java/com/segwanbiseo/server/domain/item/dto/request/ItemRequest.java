package com.segwanbiseo.server.domain.item.dto.request;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.item.entity.PurchaseChannel;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 품목 등록·수정 공통 요청 (수정은 PUT 전체 교체)
 */
public record ItemRequest(

    @Schema(description = "수취자 id (생략하면 본인)", example = "2")
    Long recipientId,

    @Schema(description = "품목명", example = "조니워커 블루")
    @NotBlank(message = "품목명은 필수입니다.")
    @Size(max = 100, message = "품목명은 100자 이하여야 합니다.")
    String itemName,

    @Schema(description = "카테고리", example = "LIQUOR")
    @NotNull(message = "카테고리는 필수입니다.")
    ItemCategory category,

    @Schema(description = "ISO 통화 코드", example = "JPY")
    @NotBlank(message = "통화는 필수입니다.")
    @Pattern(regexp = "^[A-Z]{3}$", message = "통화는 대문자 3자리 ISO 코드여야 합니다.")
    String currency,

    @Schema(description = "원래 통화 기준 단가", example = "25000.00")
    @NotNull(message = "단가는 필수입니다.")
    @DecimalMin(value = "0", inclusive = false, message = "단가는 0보다 커야 합니다.")
    @Digits(integer = 13, fraction = 2, message = "단가는 정수 13자리, 소수점 2자리 이하여야 합니다.")
    BigDecimal unitPrice,

    @Schema(description = "수량 (생략하면 1)", example = "1")
    @Min(value = 1, message = "수량은 1 이상이어야 합니다.")
    @Max(value = 999, message = "수량은 999 이하여야 합니다.")
    Integer quantity,

    @Schema(description = "용량(ml). 주류·향수는 필수", example = "750")
    @DecimalMin(value = "0", inclusive = false, message = "용량은 0보다 커야 합니다.")
    @Digits(integer = 8, fraction = 2, message = "용량은 정수 8자리, 소수점 2자리 이하여야 합니다.")
    BigDecimal volumeMl,

    @Schema(description = "구매처", example = "DUTY_FREE")
    @NotNull(message = "구매처는 필수입니다.")
    PurchaseChannel purchaseChannel,

    @Schema(description = "구매일", example = "2026-12-25")
    LocalDate purchaseDate,

    @Schema(description = "메모", example = "아빠 선물")
    @Size(max = 255, message = "메모는 255자 이하여야 합니다.")
    String memo
) {

    public int quantityOrDefault() {
        return quantity == null ? 1 : quantity;
    }
}
