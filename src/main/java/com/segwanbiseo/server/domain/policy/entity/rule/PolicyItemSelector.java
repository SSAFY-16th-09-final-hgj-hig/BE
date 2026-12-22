package com.segwanbiseo.server.domain.policy.entity.rule;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.policy.entity.converter.ItemCategorySetConverter;
import com.segwanbiseo.server.domain.policy.entity.converter.StringSetConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import java.util.Set;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * 규칙·세금 단계가 적용되는 품목 범위. 비어 있는 조건은 "모두"를 뜻한다.
 * 컬럼이 모두 NULL 이면 JPA 가 임베디드 값을 null 로 읽으므로, 엔티티는 null 을 "모두"로 다룬다.
 */
@Embeddable
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PolicyItemSelector {

    @Convert(converter = ItemCategorySetConverter.class)
    @Column(name = "selector_categories", length = 100)
    private Set<ItemCategory> categories = Set.of();

    // 세부 분류 (예: WINE, CIGARETTE)
    @Convert(converter = StringSetConverter.class)
    @Column(name = "selector_subcategories", length = 500)
    private Set<String> subcategories = Set.of();

    // 세율 분류 (예: CLOTHING)
    @Convert(converter = StringSetConverter.class)
    @Column(name = "selector_tax_classes", length = 500)
    private Set<String> taxClasses = Set.of();

    // 도수가 이 값을 초과하는 품목만 (%)
    @Column(name = "selector_alcohol_above", precision = 6, scale = 3)
    private BigDecimal alcoholAbovePercent;

    public PolicyItemSelector(Set<ItemCategory> categories, Set<String> subcategories, Set<String> taxClasses,
                              BigDecimal alcoholAbovePercent) {
        this.categories = categories == null ? Set.of() : Set.copyOf(categories);
        this.subcategories = subcategories == null ? Set.of() : Set.copyOf(subcategories);
        this.taxClasses = taxClasses == null ? Set.of() : Set.copyOf(taxClasses);
        this.alcoholAbovePercent = alcoholAbovePercent;
    }

    public Set<ItemCategory> getCategories() {
        return categories == null ? Set.of() : categories;
    }

    public Set<String> getSubcategories() {
        return subcategories == null ? Set.of() : subcategories;
    }

    public Set<String> getTaxClasses() {
        return taxClasses == null ? Set.of() : taxClasses;
    }

    public BigDecimal getAlcoholAbovePercent() {
        return alcoholAbovePercent;
    }
}
