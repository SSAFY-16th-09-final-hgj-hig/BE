package com.segwanbiseo.server.domain.exchange.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 출처별 환율: 기준 통화 1 단위 = rate 표시 통화 (예: 관세청 USD 1 = 1,380.5 KRW).
 * 원화 전용이 아니므로 다른 관할의 세관 환율(예: EUR 기준)도 같은 테이블에 저장한다.
 */
@Getter
@Entity
@Table(
    name = "exchange_rate",
    uniqueConstraints = @UniqueConstraint(name = "uk_exchange_rate_source_pair_valid",
        columnNames = {"source", "base_currency", "quote_currency", "valid_from"}),
    indexes = @Index(name = "idx_exchange_rate_lookup",
        columnList = "source, base_currency, quote_currency, valid_from")
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ExchangeRate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "exchange_rate_id")
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private RateSource source;

    // 기준 통화 (1 단위)
    @Column(name = "base_currency", nullable = false, length = 3)
    private String baseCurrency;

    // 표시 통화
    @Column(name = "quote_currency", nullable = false, length = 3)
    private String quoteCurrency;

    // 기준 통화 1 단위당 표시 통화
    @Column(nullable = false, precision = 19, scale = 8)
    private BigDecimal rate;

    @Column(name = "valid_from", nullable = false)
    private LocalDate validFrom;

    @Column(nullable = false)
    private LocalDate validTo;

    // 외부 API 에서 가져온 시각
    @Column(nullable = false)
    private LocalDateTime fetchedAt;

    @Builder
    private ExchangeRate(RateSource source, String baseCurrency, String quoteCurrency, BigDecimal rate,
                         LocalDate validFrom, LocalDate validTo, LocalDateTime fetchedAt) {
        this.source = source;
        this.baseCurrency = baseCurrency;
        this.quoteCurrency = quoteCurrency;
        this.rate = rate;
        this.validFrom = validFrom;
        this.validTo = validTo;
        this.fetchedAt = fetchedAt;
    }

    public boolean covers(LocalDate date) {
        return !date.isBefore(validFrom) && !date.isAfter(validTo);
    }

    /**
     * 같은 주의 환율을 다시 받았을 때 값을 고친다 (고시 정정 대비)
     */
    public void refresh(BigDecimal rate, LocalDate validTo, LocalDateTime fetchedAt) {
        this.rate = rate;
        this.validTo = validTo;
        this.fetchedAt = fetchedAt;
    }
}
