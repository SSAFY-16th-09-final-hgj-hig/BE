package com.segwanbiseo.server.domain.item.dto.request;

import com.segwanbiseo.server.domain.item.entity.ItemAttributes;
import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.item.entity.ItemSubcategory;
import com.segwanbiseo.server.domain.item.entity.PurchaseChannel;
import com.segwanbiseo.server.domain.item.entity.TaxClass;
import com.segwanbiseo.server.domain.recipient.entity.Recipient;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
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

    @Schema(description = "수취자 id. 목록에서 고를 때 쓴다. recipientName 과 함께 보낼 수 없고, 둘 다 생략하면 본인", example = "2")
    Long recipientId,

    @Schema(description = "직접 입력한 수취자 이름이나 관계. 같은 이름의 수취자가 있으면 연결하고, 없으면 새로 추가한다",
        example = "회사 김대리님")
    @Size(max = Recipient.NAME_MAX_LENGTH, message = "수취자 이름은 30자 이하여야 합니다.")
    String recipientName,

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

    @Schema(description = "단위(1개)당 용량(ml). 주류·향수는 필수. 750ml 2병이면 quantity 2, volumeMl 750", example = "750")
    @DecimalMin(value = "0", inclusive = false, message = "용량은 0보다 커야 합니다.")
    @Digits(integer = 8, fraction = 2, message = "용량은 정수 8자리, 소수점 2자리 이하여야 합니다.")
    BigDecimal volumeMl,

    @Schema(description = "세부 분류. 종류를 모르면 상위 분류(SPIRIT, OTHER_LIQUOR, OTHER_TOBACCO)를 넣는다",
        example = "WHISKY")
    ItemSubcategory subcategory,

    @Schema(description = "알코올 도수(%). 주류만", example = "40")
    @DecimalMin(value = "0", inclusive = false, message = "도수는 0보다 커야 합니다.")
    @DecimalMax(value = "100", message = "도수는 100 이하여야 합니다.")
    @Digits(integer = 3, fraction = 2, message = "도수는 소수점 2자리 이하여야 합니다.")
    BigDecimal alcoholPercent,

    @Schema(description = "단위(1개)당 중량(g)", example = "50")
    @DecimalMin(value = "0", inclusive = false, message = "중량은 0보다 커야 합니다.")
    @Digits(integer = 8, fraction = 2, message = "중량은 정수 8자리, 소수점 2자리 이하여야 합니다.")
    BigDecimal massGram,

    @Schema(description = "단위(1개)당 개비 수. 담배만 (1갑 20, 1보루 200)", example = "200")
    @Min(value = 1, message = "개비 수는 1 이상이어야 합니다.")
    @Max(value = 10000, message = "개비 수는 10000 이하여야 합니다.")
    Integer piecesPerUnit,

    @Schema(description = "동일 품목 그룹 키 (생략하면 품목명으로 묶음). 이름이 달라도 같은 물건이면 같은 값을 넣는다",
        example = "도쿄 바나나")
    @Size(max = 100, message = "그룹 키는 100자 이하여야 합니다.")
    String groupKey,

    @Schema(description = "세율 분류. 일반 품목만", example = "CLOTHING")
    TaxClass taxClass,

    @Schema(description = "구매처", example = "DUTY_FREE")
    @NotNull(message = "구매처는 필수입니다.")
    PurchaseChannel purchaseChannel,

    @Schema(description = "내국물품(국산품) 여부 (생략하면 false). 입국장 면세점·인도장에서 받은 내국물품은 한도에서 먼저 공제한다",
        example = "false")
    Boolean domesticProduct,

    @Schema(description = "구매일", example = "2026-12-25")
    LocalDate purchaseDate,

    @Schema(description = "메모", example = "아빠 선물")
    @Size(max = 255, message = "메모는 255자 이하여야 합니다.")
    String memo
) {

    /**
     * 공백뿐인 이름은 입력하지 않은 것으로 본다
     */
    public boolean hasRecipientName() {
        return recipientName != null && !recipientName.isBlank();
    }

    public int quantityOrDefault() {
        return quantity == null ? 1 : quantity;
    }

    public ItemAttributes attributes() {
        return new ItemAttributes(subcategory, alcoholPercent, massGram, piecesPerUnit, groupKey, taxClass,
            Boolean.TRUE.equals(domesticProduct));
    }
}
