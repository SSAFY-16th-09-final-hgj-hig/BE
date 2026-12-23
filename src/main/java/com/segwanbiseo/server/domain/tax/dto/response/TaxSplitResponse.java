package com.segwanbiseo.server.domain.tax.dto.response;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeclarationScenario;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;

public record TaxSplitResponse(
    @Schema(description = "계산 근거") CalculationBasisResponse basis,
    @Schema(description = "수취자별 품목") List<RecipientResponse> recipients,
    @Schema(description = "신고 상황별 분배") List<ScenarioResponse> scenarios
) {

    public record RecipientResponse(
        @Schema(description = "수취자 id (본인 수취자가 아직 없으면 null)", example = "2") Long recipientId,
        @Schema(description = "이름이나 관계", example = "엄마") String name,
        @Schema(description = "본인 여부", example = "false") boolean self,
        @Schema(description = "품목 합계 (세금 통화, 면세분 포함)", example = "1337880") BigDecimal itemTotal,
        @Schema(description = "과세 대상 금액 (공제 후)", example = "267576") BigDecimal taxableValue,
        @Schema(description = "품목") List<ItemResponse> items
    ) {
    }

    public record ItemResponse(
        @Schema(description = "품목 id", example = "1") Long itemId,
        @Schema(description = "품목명", example = "코트") String itemName,
        @Schema(description = "카테고리", example = "GENERAL") ItemCategory category,
        @Schema(description = "수량", example = "1") int quantity,
        @Schema(description = "환산 금액 (세금 통화)", example = "1337880") BigDecimal value
    ) {
    }

    public record ScenarioResponse(
        @Schema(description = "신고 상황", example = "SELF_REPORTED") DeclarationScenario scenario,
        @Schema(description = "총 세액 (분담 세액의 합과 같다)", example = "28090") BigDecimal total,
        @Schema(description = "수취자별 청구. 본인이 항상 첫 번째이고, 나누고 남은 끝전은 본인이 낸다")
        List<ShareResponse> shares
    ) {
    }

    public record ShareResponse(
        @Schema(description = "수취자 id (본인 수취자가 아직 없으면 null)", example = "2") Long recipientId,
        @Schema(description = "이름이나 관계", example = "엄마") String name,
        @Schema(description = "분담 세액", example = "28090") BigDecimal taxShare,
        @Schema(description = "청구 금액 (품목 합계 + 분담 세액)", example = "1365970") BigDecimal billingAmount,
        @Schema(description = "복사해서 보낼 청구 내역") String billingText
    ) {
    }
}
