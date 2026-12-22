package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

/**
 * 한도를 비교할 때 사용량을 어디까지 묶어서 합하는지
 */
public enum AggregationScope {
    UNIT,        // 물품 1개씩 따로
    LINE,        // 품목 행(같은 상품 x 수량)마다
    ITEM_GROUP,  // 동일 품목 그룹마다 (예: 일본 "1품목마다 해외 시가 합계")
    SELECTOR,    // 규칙에 해당하는 물품 전체 (카테고리 단위)
    ALL          // 규칙에 해당하는 물품 전체 (SELECTOR 와 같지만 선택자가 전체 품목일 때 의미를 드러냄)
}
