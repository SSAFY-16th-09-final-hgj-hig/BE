package com.segwanbiseo.server.domain.tax.calculator.allocation;

import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ItemSelector;

/**
 * 선택자 판정
 */
public final class SelectorMatcher {

    public static final String MISSING_ALCOHOL_PERCENT = "alcoholPercent";

    private SelectorMatcher() {
    }

    public static MatchResult match(ItemSelector selector, TaxableItem item) {
        if (!selector.categories().isEmpty() && !selector.categories().contains(item.category())) {
            return MatchResult.NO_MATCH;
        }
        if (!selector.subcategories().isEmpty()
            && (item.subcategory() == null || !selector.subcategories().contains(item.subcategory()))) {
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
