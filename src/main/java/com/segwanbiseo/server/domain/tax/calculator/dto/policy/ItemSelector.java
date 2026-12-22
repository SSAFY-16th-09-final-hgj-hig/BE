package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import java.math.BigDecimal;
import java.util.Set;

/**
 * 규칙·세금 단계가 적용되는 품목의 범위. 비어 있는 조건은 "모두"를 뜻한다.
 *
 * @param categories          카테고리
 * @param subcategories       세부 분류 (예: SPIRITS, WINE, CIGARETTE)
 * @param taxClasses          세율 분류 (예: CLOTHING)
 * @param alcoholAbovePercent 도수가 이 값을 초과하는 품목만 (예: EU 22% 초과 증류주)
 */
public record ItemSelector(
    Set<ItemCategory> categories,
    Set<String> subcategories,
    Set<String> taxClasses,
    BigDecimal alcoholAbovePercent
) {

    public ItemSelector {
        categories = categories == null ? Set.of() : Set.copyOf(categories);
        subcategories = subcategories == null ? Set.of() : Set.copyOf(subcategories);
        taxClasses = taxClasses == null ? Set.of() : Set.copyOf(taxClasses);
    }

    public static ItemSelector all() {
        return new ItemSelector(null, null, null, null);
    }

    public static ItemSelector of(ItemCategory... categories) {
        return new ItemSelector(Set.of(categories), null, null, null);
    }

    public ItemSelector withSubcategories(String... values) {
        return new ItemSelector(categories, Set.of(values), taxClasses, alcoholAbovePercent);
    }

    public ItemSelector withTaxClasses(String... values) {
        return new ItemSelector(categories, subcategories, Set.of(values), alcoholAbovePercent);
    }

    public ItemSelector withAlcoholAbove(BigDecimal percent) {
        return new ItemSelector(categories, subcategories, taxClasses, percent);
    }

    /**
     * 구체적일수록 큰 값. 같은 세금 항목에 단계가 여러 개면 가장 구체적인 단계를 쓴다.
     */
    public int specificity() {
        int score = 0;
        if (!categories.isEmpty()) {
            score += 1;
        }
        if (!subcategories.isEmpty()) {
            score += 2;
        }
        if (alcoholAbovePercent != null) {
            score += 2;
        }
        if (!taxClasses.isEmpty()) {
            score += 4;
        }
        return score;
    }
}
