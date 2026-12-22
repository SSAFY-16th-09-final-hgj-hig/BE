package com.segwanbiseo.server.domain.regulation.dto.request;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.regulation.entity.RegulationCategory;
import com.segwanbiseo.server.domain.regulation.entity.TravelDirection;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * 규정 검색 조건. query 외에는 선택이며, 값이 있을 때만 필터로 쓴다.
 */
public record RegulationSearchCondition(
    String query,
    @Nullable String countryCode,
    @Nullable TravelDirection direction,
    @Nullable RegulationCategory category,
    List<ItemCategory> itemCategories
) {

    public RegulationSearchCondition {
        itemCategories = itemCategories == null ? List.of() : List.copyOf(itemCategories);
    }

    public static RegulationSearchCondition of(String query) {
        return new RegulationSearchCondition(query, null, null, null, List.of());
    }
}
