package com.segwanbiseo.server.domain.item.entity;

import java.math.BigDecimal;

/**
 * 세액 계산용 품목 속성 (모두 선택값). 없으면 그 값이 필요한 규칙은 판정 불가(INDETERMINATE)가 된다.
 *
 * @param subcategory    세부 분류 (주류·담배)
 * @param alcoholPercent 알코올 도수 %
 * @param massGram       단위당 중량 g
 * @param piecesPerUnit  단위당 개비 수
 * @param groupKey       동일 품목 그룹 키 (직접 지정할 때만)
 * @param taxClass       세율 분류 (일반 품목)
 * @param domesticProduct 내국물품(국산품) 여부
 */
public record ItemAttributes(
    ItemSubcategory subcategory,
    BigDecimal alcoholPercent,
    BigDecimal massGram,
    Integer piecesPerUnit,
    String groupKey,
    TaxClass taxClass,
    boolean domesticProduct
) {

    public static ItemAttributes none() {
        return new ItemAttributes(null, null, null, null, null, null, false);
    }
}
