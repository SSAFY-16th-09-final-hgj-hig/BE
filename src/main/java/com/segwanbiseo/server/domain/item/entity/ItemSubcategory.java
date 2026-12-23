package com.segwanbiseo.server.domain.item.entity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 카테고리 안의 세부 분류. 국가마다 주류·담배 한도와 세율을 세부 분류로 나누므로 계산에 쓴다.
 * 정책 데이터(선택자의 subcategories)는 이 이름을 그대로 참조한다.
 *
 * 상위 분류가 있으면 상위 분류를 가리키는 정책에도 해당한다.
 * 예) 위스키는 "증류주 1L"(EU) 규칙과 "위스키 관세 20%"(한국) 규칙에 모두 해당한다.
 */
@Getter
@RequiredArgsConstructor
public enum ItemSubcategory {
    // 주류
    SPIRIT(ItemCategory.LIQUOR, null, "증류주 (종류를 모를 때)"),
    WHISKY(ItemCategory.LIQUOR, SPIRIT, "위스키"),
    BRANDY(ItemCategory.LIQUOR, SPIRIT, "브랜디 (코냑 등)"),
    SOJU(ItemCategory.LIQUOR, SPIRIT, "소주·고량주"),
    OTHER_SPIRIT(ItemCategory.LIQUOR, SPIRIT, "기타 증류주 (보드카·럼·진·데킬라 등)"),
    WINE(ItemCategory.LIQUOR, null, "와인"),
    BEER(ItemCategory.LIQUOR, null, "맥주"),
    OTHER_LIQUOR(ItemCategory.LIQUOR, null, "기타 주류"),
    FRUIT_WINE(ItemCategory.LIQUOR, OTHER_LIQUOR, "과실주 (사과주·배주 등, 와인 제외)"),
    SAKE(ItemCategory.LIQUOR, OTHER_LIQUOR, "일본 청주 (사케)"),
    GRAIN_WINE(ItemCategory.LIQUOR, OTHER_LIQUOR, "곡물 발효주 (약주·한국식 청주·황주)"),
    TAKJU(ItemCategory.LIQUOR, OTHER_LIQUOR, "탁주 (막걸리)"),

    // 담배
    CIGARETTE(ItemCategory.TOBACCO, null, "궐련"),
    CIGAR(ItemCategory.TOBACCO, null, "시가"),
    HEATED(ItemCategory.TOBACCO, null, "궐련형 전자담배(가열식)"),
    LIQUID(ItemCategory.TOBACCO, null, "액상형 전자담배"),
    OTHER_ECIGARETTE(ItemCategory.TOBACCO, null, "기타 유형 전자담배"),
    OTHER_TOBACCO(ItemCategory.TOBACCO, null, "기타 담배 (종류를 모를 때)"),
    PIPE_TOBACCO(ItemCategory.TOBACCO, OTHER_TOBACCO, "파이프 담배·각련"),
    WATER_PIPE(ItemCategory.TOBACCO, OTHER_TOBACCO, "물담배"),
    CHEWING_TOBACCO(ItemCategory.TOBACCO, OTHER_TOBACCO, "씹는·머금는 담배"),
    SNUFF(ItemCategory.TOBACCO, OTHER_TOBACCO, "냄새 맡는 담배");

    private static final Map<String, ItemSubcategory> BY_NAME = Arrays.stream(values())
        .collect(Collectors.toUnmodifiableMap(Enum::name, Function.identity()));

    private final ItemCategory category;
    private final ItemSubcategory parent;
    private final String description;

    public boolean belongsTo(ItemCategory category) {
        return this.category == category;
    }

    /**
     * 자신부터 상위 분류까지의 이름 (예: WHISKY -> [WHISKY, SPIRIT]). 모르는 이름이면 그 이름만 돌려준다.
     */
    public static List<String> lineage(String name) {
        if (name == null) {
            return List.of();
        }
        List<String> names = new ArrayList<>(List.of(name));
        ItemSubcategory current = BY_NAME.get(name);
        while (current != null && current.parent != null) {
            current = current.parent;
            names.add(current.name());
        }
        return names;
    }
}
