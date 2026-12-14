package com.segwanbiseo.server.domain.receipt.entity;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 영수증에서 인식된 임시 품목. 사용자가 확정하면 PurchaseItem 으로 옮겨진다.
 */
@Getter
@Entity
@Table(name = "receipt_draft_item")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReceiptDraftItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "draft_item_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receipt_id", nullable = false)
    private Receipt receipt;

    @Column(nullable = false)
    private String itemName;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)")
    private ItemCategory suggestedCategory;

    @Column(precision = 15, scale = 2)
    private BigDecimal unitPrice;

    private Integer quantity;

    // 주류/향수 용량
    @Column(precision = 10, scale = 2)
    private BigDecimal volumeMl;

    // 인식 신뢰도 (0.0000 ~ 1.0000)
    @Column(precision = 5, scale = 4)
    private BigDecimal confidenceScore;

    // 신뢰도가 낮아 사용자 확인이 필요한 항목
    @Column(nullable = false)
    private boolean lowConfidence;

    @Builder
    private ReceiptDraftItem(Receipt receipt, String itemName, ItemCategory suggestedCategory,
                             BigDecimal unitPrice, Integer quantity, BigDecimal volumeMl,
                             BigDecimal confidenceScore, boolean lowConfidence) {
        this.receipt = receipt;
        this.itemName = itemName;
        this.suggestedCategory = suggestedCategory;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.volumeMl = volumeMl;
        this.confidenceScore = confidenceScore;
        this.lowConfidence = lowConfidence;
    }
}
