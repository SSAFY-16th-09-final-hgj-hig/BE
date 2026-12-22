package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

/**
 * 한도를 넘었을 때 어디까지 과세하는지
 */
public enum TaxationMode {
    EXCESS_ONLY,     // 한도를 넘는 부분만 과세 (한국 기본 면세)
    CATEGORY_FULL,   // 규칙에 해당하는 물품 전체를 면세하지 않음 (카테고리 전체 과세)
    ALL_FULL,        // 계산 대상 물품 전체를 과세 (다른 규칙으로 면세된 물품 포함)
    ITEM_SELECTION   // 한도 안에 들어가는 물품 조합을 여행자에게 유리하게 골라 면세 (일본 기본 면세)
}
