package com.segwanbiseo.server.domain.item.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 일반 품목의 세율 분류. 같은 일반 품목이라도 국가별로 세율이 다르다 (예: 한국 간이세율 의류 18%, 모피 19%).
 * 어느 분류에 어떤 세율을 쓰는지는 정책 데이터(세금 단계의 taxClasses)가 정한다.
 */
@Getter
@RequiredArgsConstructor
public enum TaxClass {

    GENERAL("일반"),
    CLOTHING("의류·직물"),
    LEATHER_CLOTHING("가죽 의류"),
    FOOTWEAR("신발"),
    FUR("모피 의류"),
    BAG("가방"),
    WATCH("시계"),
    JEWELRY("보석·귀금속"),
    DEER_ANTLER("녹용"),
    GAMING_DEVICE("오락·도박 기기");

    private final String description;
}
