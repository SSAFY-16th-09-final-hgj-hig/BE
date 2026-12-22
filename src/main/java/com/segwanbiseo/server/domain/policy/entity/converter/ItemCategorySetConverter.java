package com.segwanbiseo.server.domain.policy.entity.converter;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import jakarta.persistence.Converter;

@Converter
public class ItemCategorySetConverter extends EnumSetConverter<ItemCategory> {

    public ItemCategorySetConverter() {
        super(ItemCategory.class);
    }
}
