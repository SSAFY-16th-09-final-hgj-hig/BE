package com.segwanbiseo.server.domain.item.dto.request;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.item.entity.PurchaseChannel;

/**
 * 품목 목록 필터. 모든 값은 선택이며, 넘긴 값끼리는 AND 조건.
 */
public record ItemSearchCondition(
    Long recipientId,
    ItemCategory category,
    PurchaseChannel purchaseChannel,
    String currency
) {
}
