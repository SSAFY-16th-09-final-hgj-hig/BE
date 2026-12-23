package com.segwanbiseo.server.domain.tax.dto.response;

/**
 * 결과와 함께 안내할 내용의 종류
 */
public enum NoticeCode {
    MISSING_TRAVELER_INPUT,     // 여행자 조건을 입력해야 확정할 수 있음
    MISSING_ITEM_INPUT,         // 품목 정보를 입력해야 확정할 수 있음
    UNKNOWN_TAX_RATE,           // 품목 종류를 몰라 세율을 정할 수 없음
    OVER_RATE_LIMIT,            // 물품 가격이 세율의 적용 상한을 넘음
    ALL_ITEMS_TAXED,            // 한도를 넘어 이미 면세한 물품까지 전부 과세
    EXCHANGE_RATE_SUBSTITUTED,  // 입국일 환율이 없어 직전 환율을 씀
    EXCHANGE_RATE_REFERENCE     // 관할의 공식 환율이 아닌 참고용 환율을 씀
}
