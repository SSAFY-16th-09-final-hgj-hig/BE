package com.segwanbiseo.server.domain.tax.calculator.dto.result;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 품목 행별 면세·과세 결과 (금액은 세금 통화, 절사 전)
 *
 * @param exemptValue         면세된 금액
 * @param taxableValue        과세 대상 금액 (공제 후)
 * @param taxableLimitValue   과세 대상 금액 (한도 통화)
 * @param exemptedByRules     면세를 적용한 규칙
 * @param taxComponents       세금 항목별 금액
 * @param itemTax             세금 항목 합계
 */
public record ItemAssessment(
    Long itemId,
    Long recipientId,
    BigDecimal exemptValue,
    BigDecimal taxableValue,
    BigDecimal taxableLimitValue,
    List<String> exemptedByRules,
    Map<String, BigDecimal> taxComponents,
    BigDecimal itemTax
) {
}
