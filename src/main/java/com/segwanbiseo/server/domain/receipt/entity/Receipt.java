package com.segwanbiseo.server.domain.receipt.entity;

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
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "receipt")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Receipt extends BaseEntity {

    public static final int MAX_RETRY_COUNT = 3;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "receipt_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    // S3 경로: {회원}/{여행}/{UUID}
    @Column(nullable = false, unique = true)
    private String s3Key;

    @Column(nullable = false)
    private String originalFilename;

    // image/jpeg, image/png
    @Column(nullable = false, length = 50)
    private String contentType;

    @Column(nullable = false)
    private Long fileSize;

    // ---- OCR 로 인식된 값 ----
    private String storeName;

    private LocalDate paymentDate;

    @Column(length = 3)
    private String detectedCurrency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private ReceiptStatus status;

    // 파싱 재시도 횟수 (최대 3회)
    @Column(nullable = false)
    private int retryCount;

    private String failReason;

    @Builder
    private Receipt(Trip trip, String s3Key, String originalFilename, String contentType, Long fileSize) {
        this.trip = trip;
        this.s3Key = s3Key;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.fileSize = fileSize;
        this.status = ReceiptStatus.UPLOADED;
        this.retryCount = 0;
    }

    /**
     * 실패한 뒤 다시 시작할 때만 재시도 횟수를 센다.
     */
    public void startParsing() {
        if (status == ReceiptStatus.FAILED) {
            this.retryCount++;
        }
        this.status = ReceiptStatus.PARSING;
        this.failReason = null;
    }

    public void completeParsing(String storeName, LocalDate paymentDate, String detectedCurrency) {
        this.storeName = storeName;
        this.paymentDate = paymentDate;
        this.detectedCurrency = detectedCurrency;
        this.status = ReceiptStatus.READY;
    }

    public void failParsing(String failReason) {
        this.failReason = failReason;
        this.status = ReceiptStatus.FAILED;
    }

    public boolean canRetry() {
        return retryCount < MAX_RETRY_COUNT;
    }

    public void confirm() {
        this.status = ReceiptStatus.CONFIRMED;
    }
}
