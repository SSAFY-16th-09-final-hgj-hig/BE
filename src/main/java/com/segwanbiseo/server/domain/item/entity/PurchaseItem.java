package com.segwanbiseo.server.domain.item.entity;

import com.segwanbiseo.server.domain.receipt.entity.Receipt;
import com.segwanbiseo.server.domain.recipient.entity.Recipient;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import com.segwanbiseo.server.global.common.entity.BaseEntity;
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
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 여행 중 구매한 품목 (면세 한도 계산의 원장)
 */
@Getter
@Entity
@Table(name = "purchase_item")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PurchaseItem extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "item_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recipient_id", nullable = false)
    private Recipient recipient;

    // 영수증으로 확정된 경우에만 연결 (직접 입력은 NULL)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receipt_id")
    private Receipt receipt;

    @Column(nullable = false)
    private String itemName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private ItemCategory category;

    // ISO 통화 코드 (USD, JPY, EUR, KRW 등)
    @Column(nullable = false, length = 3)
    private String currency;

    // 원래 통화 기준 단가
    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPrice;

    @Column(nullable = false)
    private int quantity;

    // 주류/향수는 필수
    @Column(precision = 10, scale = 2)
    private BigDecimal volumeMl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private PurchaseChannel purchaseChannel;

    private LocalDate purchaseDate;

    private String memo;

    @Builder
    private PurchaseItem(Trip trip, Recipient recipient, Receipt receipt, String itemName,
                         ItemCategory category, String currency, BigDecimal unitPrice, int quantity,
                         BigDecimal volumeMl, PurchaseChannel purchaseChannel, LocalDate purchaseDate,
                         String memo) {
        this.trip = trip;
        this.recipient = recipient;
        this.receipt = receipt;
        this.itemName = itemName;
        this.category = category;
        this.currency = currency;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.volumeMl = volumeMl;
        this.purchaseChannel = purchaseChannel;
        this.purchaseDate = purchaseDate;
        this.memo = memo;
    }

    /**
     * 원래 통화 기준 총액 (단가 x 수량)
     */
    public BigDecimal getTotalPrice() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    public void changeRecipient(Recipient recipient) {
        this.recipient = recipient;
    }

    /**
     * 품목 정보 전체 교체 (PUT). 여행과 영수증 연결은 바꾸지 않는다.
     */
    public void update(Recipient recipient, String itemName, ItemCategory category, String currency,
                       BigDecimal unitPrice, int quantity, BigDecimal volumeMl,
                       PurchaseChannel purchaseChannel, LocalDate purchaseDate, String memo) {
        this.recipient = recipient;
        this.itemName = itemName;
        this.category = category;
        this.currency = currency;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.volumeMl = volumeMl;
        this.purchaseChannel = purchaseChannel;
        this.purchaseDate = purchaseDate;
        this.memo = memo;
    }
}
