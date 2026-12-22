package com.segwanbiseo.server.domain.tax.calculator.dto.result;

import java.math.BigDecimal;

/**
 * 수취자별 분배
 *
 * @param itemTotal     수취자 품목 합계 (세금 통화, 면세분 포함)
 * @param taxableValue  공제 후 과세 대상 금액 (분배 비율 기준)
 * @param taxShare      분담 세액
 * @param billingAmount 청구 금액 = 품목 합계 + 분담 세액
 */
public record RecipientShare(
    Long recipientId,
    BigDecimal itemTotal,
    BigDecimal taxableValue,
    BigDecimal taxShare,
    BigDecimal billingAmount
) {
}
