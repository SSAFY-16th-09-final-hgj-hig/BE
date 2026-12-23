package com.segwanbiseo.server.domain.receipt.parsing;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 영수증에서 읽은 값. 읽지 못했거나 저장할 수 없는 값은 null 이다.
 */
public record ParsedReceipt(String storeName, LocalDate paymentDate, String currency, List<Item> items) {

    /**
     * @param unitPrice  원래 통화 기준 1개 가격
     * @param volumeMl   1개당 용량 (주류·향수)
     * @param confidence 0.0000 ~ 1.0000
     */
    public record Item(
        String itemName,
        ItemCategory category,
        BigDecimal unitPrice,
        Integer quantity,
        BigDecimal volumeMl,
        BigDecimal confidence
    ) {

        private static final BigDecimal LOW_CONFIDENCE_THRESHOLD = new BigDecimal("0.8");

        /**
         * 점수가 낮거나, 등록에 꼭 필요한 값이 비어 있으면 사용자가 확인해야 한다.
         */
        public boolean isLowConfidence() {
            return confidence.compareTo(LOW_CONFIDENCE_THRESHOLD) < 0
                || category == null
                || unitPrice == null
                || quantity == null
                || (needsVolume() && volumeMl == null);
        }

        private boolean needsVolume() {
            return category == ItemCategory.LIQUOR || category == ItemCategory.PERFUME;
        }
    }
}
