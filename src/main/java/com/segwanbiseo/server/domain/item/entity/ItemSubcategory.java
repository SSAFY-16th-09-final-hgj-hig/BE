package com.segwanbiseo.server.domain.item.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 카테고리 안의 세부 분류. 국가마다 주류·담배 한도를 세부 분류로 나누므로 계산에 쓴다.
 * 정책 데이터(선택자의 subcategories)는 이 이름을 그대로 참조한다.
 */
@Getter
@RequiredArgsConstructor
public enum ItemSubcategory {

    // 주류
    SPIRIT(ItemCategory.LIQUOR, "증류주"),
    WINE(ItemCategory.LIQUOR, "와인"),
    BEER(ItemCategory.LIQUOR, "맥주"),
    OTHER_LIQUOR(ItemCategory.LIQUOR, "기타 주류"),

    // 담배
    CIGARETTE(ItemCategory.TOBACCO, "궐련"),
    CIGAR(ItemCategory.TOBACCO, "시가"),
    HEATED(ItemCategory.TOBACCO, "궐련형 전자담배(가열식)"),
    LIQUID(ItemCategory.TOBACCO, "액상형 전자담배"),
    OTHER_TOBACCO(ItemCategory.TOBACCO, "기타 담배 (파이프·각련 등)");

    private final ItemCategory category;
    private final String description;

    public boolean belongsTo(ItemCategory category) {
        return this.category == category;
    }
}
