package com.segwanbiseo.server.domain.tax.service;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeclarationScenario;
import com.segwanbiseo.server.domain.tax.dto.response.TaxSplitResponse.RecipientResponse;
import java.math.BigDecimal;

/**
 * 수취자에게 복사해 보낼 청구 내역
 */
final class BillingText {

    private BillingText() {
    }

    static String create(String tripTitle, DeclarationScenario scenario, RecipientResponse recipient, BigDecimal tax,
                         BigDecimal billing, boolean confirmed, Money money) {
        StringBuilder text = new StringBuilder()
            .append("[").append(tripTitle).append("] ").append(recipient.name()).append(" 청구 내역\n");
        recipient.items().forEach(item -> text.append("- ").append(item.itemName()).append(" x ")
            .append(item.quantity()).append(": ").append(money.format(item.value())).append("\n"));
        text.append("품목 합계: ").append(money.format(recipient.itemTotal())).append("\n")
            .append("분담 세금 (").append(label(scenario)).append("): ").append(money.format(tax)).append("\n")
            .append("청구 금액: ").append(money.format(billing)).append("\n")
            .append("※ 세관 환율로 계산한 예상 금액입니다.");
        if (!confirmed) {
            text.append(" 입력이 부족하거나 계산하지 못한 품목이 있어 금액이 달라질 수 있습니다.");
        }
        return text.toString();
    }

    private static String label(DeclarationScenario scenario) {
        return switch (scenario) {
            case SELF_REPORTED -> "자진신고";
            case UNDECLARED -> "미신고";
            case REPEATED_UNDECLARED -> "반복 미신고";
        };
    }
}
