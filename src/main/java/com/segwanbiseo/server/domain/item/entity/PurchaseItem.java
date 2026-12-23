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
import org.hibernate.annotations.ColumnDefault;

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

    // 단위(1개)당 용량 ml. 주류·향수는 필수 (예: 750ml 2병이면 quantity 2, volumeMl 750)
    @Column(precision = 10, scale = 2)
    private BigDecimal volumeMl;

    // 세부 분류 (주류·담배)
    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)")
    private ItemSubcategory subcategory;

    // 알코올 도수 % (주류)
    @Column(precision = 5, scale = 2)
    private BigDecimal alcoholPercent;

    // 단위당 중량 g (기타 담배 250g 등)
    @Column(precision = 10, scale = 2)
    private BigDecimal massGram;

    // 단위당 개비 수 (담배 1보루 = 200개비)
    private Integer piecesPerUnit;

    // 동일 품목 그룹 키를 직접 지정한 경우만 저장 (없으면 품목명을 정규화해 쓴다)
    @Column(length = 100)
    private String groupKey;

    // 세율 분류 (일반 품목)
    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(30)")
    private TaxClass taxClass;

    // 내국물품(국산품) 여부. 입국장 면세점·인도장에서 받은 내국물품은 한국 기본 한도에서 먼저 공제한다
    @ColumnDefault("false")
    @Column(nullable = false)
    private boolean domesticProduct;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private PurchaseChannel purchaseChannel;

    private LocalDate purchaseDate;

    private String memo;

    @Builder
    private PurchaseItem(Trip trip, Recipient recipient, Receipt receipt, String itemName,
                         ItemCategory category, String currency, BigDecimal unitPrice, int quantity,
                         BigDecimal volumeMl, PurchaseChannel purchaseChannel, LocalDate purchaseDate,
                         String memo, ItemAttributes attributes) {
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
        applyAttributes(attributes);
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
                       PurchaseChannel purchaseChannel, LocalDate purchaseDate, String memo,
                       ItemAttributes attributes) {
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
        applyAttributes(attributes);
    }

    /**
     * 같은 품목끼리 합산할 때 쓰는 키 (일본 소액 면세 "1품목마다" 등). 직접 지정하지 않았으면 품목명을 정규화한다.
     */
    public String getEffectiveGroupKey() {
        return groupKey != null ? groupKey : GroupKeys.normalize(itemName);
    }

    /**
     * 입국장 면세점·인도장에서 받은 내국물품인지 (계산 엔진 입력)
     */
    public boolean isArrivalDomestic() {
        return domesticProduct && purchaseChannel == PurchaseChannel.ARRIVAL_DUTY_FREE;
    }

    public ItemAttributes getAttributes() {
        return new ItemAttributes(subcategory, alcoholPercent, massGram, piecesPerUnit, groupKey, taxClass,
            domesticProduct);
    }

    private void applyAttributes(ItemAttributes attributes) {
        ItemAttributes values = attributes == null ? ItemAttributes.none() : attributes;
        this.subcategory = values.subcategory();
        this.alcoholPercent = values.alcoholPercent();
        this.massGram = values.massGram();
        this.piecesPerUnit = values.piecesPerUnit();
        this.groupKey = values.groupKey() == null ? null : GroupKeys.normalize(values.groupKey());
        this.taxClass = values.taxClass();
        this.domesticProduct = values.domesticProduct();
    }
}
