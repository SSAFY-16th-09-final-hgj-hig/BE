package com.segwanbiseo.server.domain.tax.calculator.allocation;

import com.segwanbiseo.server.domain.item.entity.ItemSubcategory;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ItemSelector;
import java.util.List;

/**
 * 선택자 판정
 */
public final class SelectorMatcher {

    public static final String MISSING_ALCOHOL_PERCENT = "alcoholPercent";

    private static final int NOT_FOUND = -1;

    private SelectorMatcher() {
    }

    /**
     * 선택자의 세부 분류가 품목과 얼마나 가까운지. 같은 분류(또는 조건 없음)면 0, 바로 위 분류면 1, 해당하지 않으면 -1
     */
    public static int subcategoryDistance(ItemSelector selector, TaxableItem item) {
        if (selector.subcategories().isEmpty()) {
            return 0;
        }
        List<String> lineage = ItemSubcategory.lineage(item.subcategory());
        for (int i = 0; i < lineage.size(); i++) {
            if (selector.subcategories().contains(lineage.get(i))) {
                return i;
            }
        }
        return NOT_FOUND;
    }

    public static MatchResult match(ItemSelector selector, TaxableItem item) {
        if (!selector.categories().isEmpty() && !selector.categories().contains(item.category())) {
            return MatchResult.NO_MATCH;
        }
        if (subcategoryDistance(selector, item) == NOT_FOUND) {
            return MatchResult.NO_MATCH;
        }
        if (!selector.taxClasses().isEmpty()
            && (item.taxClass() == null || !selector.taxClasses().contains(item.taxClass()))) {
            return MatchResult.NO_MATCH;
        }
        if (selector.alcoholAbovePercent() != null) {
            if (item.alcoholPercent() == null) {
                return MatchResult.UNKNOWN;
            }
            if (item.alcoholPercent().compareTo(selector.alcoholAbovePercent()) <= 0) {
                return MatchResult.NO_MATCH;
            }
        }
        return MatchResult.MATCH;
    }
}
