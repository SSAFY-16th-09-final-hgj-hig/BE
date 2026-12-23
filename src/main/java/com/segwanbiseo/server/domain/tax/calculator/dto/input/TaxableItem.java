package com.segwanbiseo.server.domain.tax.calculator.dto.input;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import java.math.BigDecimal;

/**
 * 계산 대상 품목 행. 금액은 호출하는 쪽에서 한도 통화와 세금 통화로 미리 환산해 넣는다.
 *
 * @param itemId          품목 ID
 * @param recipientId     수취자 ID (세액 분배 기준)
 * @param category        카테고리
 * @param subcategory     세부 분류 (예: SPIRITS, WINE, CIGARETTE, CIGAR)
 * @param groupKey        동일 품목 그룹 키 (없으면 품목 행 단위)
 * @param taxClass        세율 분류 (예: CLOTHING)
 * @param quantity        수량
 * @param limitValue      행 전체 금액 (한도 통화)
 * @param taxValue        행 전체 금액 (세금 통화, 과세 가격)
 * @param volumeMlPerUnit 단위당 용량 (ml)
 * @param massGramPerUnit 단위당 중량 (g)
 * @param piecesPerUnit   단위당 개수 (예: 담배 1보루 = 200개비). null 이면 1
 * @param alcoholPercent  알코올 도수 (%)
 * @param arrivalDomestic 입국장 면세점·인도장에서 받은 내국물품인지 (한국은 기본 한도에서 먼저 공제)
 */
public record TaxableItem(
    Long itemId,
    Long recipientId,
    ItemCategory category,
    String subcategory,
    String groupKey,
    String taxClass,
    int quantity,
    BigDecimal limitValue,
    BigDecimal taxValue,
    BigDecimal volumeMlPerUnit,
    BigDecimal massGramPerUnit,
    BigDecimal piecesPerUnit,
    BigDecimal alcoholPercent,
    boolean arrivalDomestic
) {

    public TaxableItem(Long itemId, Long recipientId, ItemCategory category, String subcategory, String groupKey,
                       String taxClass, int quantity, BigDecimal limitValue, BigDecimal taxValue,
                       BigDecimal volumeMlPerUnit, BigDecimal massGramPerUnit, BigDecimal piecesPerUnit,
                       BigDecimal alcoholPercent) {
        this(itemId, recipientId, category, subcategory, groupKey, taxClass, quantity, limitValue, taxValue,
            volumeMlPerUnit, massGramPerUnit, piecesPerUnit, alcoholPercent, false);
    }
}
