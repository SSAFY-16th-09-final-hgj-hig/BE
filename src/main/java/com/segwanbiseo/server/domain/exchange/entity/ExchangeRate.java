package com.segwanbiseo.server.domain.exchange.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 관세청 과세환율 (주 단위로 고시되어 적용 기간을 가진다)
 */
@Getter
@Entity
@Table(
    name = "exchange_rate",
    indexes = @Index(name = "idx_exchange_rate_currency_valid", columnList = "currency_code, valid_from")
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ExchangeRate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "exchange_rate_id")
    private Long id;

    // ISO 통화 코드 (USD, JPY, EUR 등)
    @Column(nullable = false, length = 3)
    private String currencyCode;

    // 1 단위당 원화 (과세환율)
    @Column(nullable = false, precision = 15, scale = 6)
    private BigDecimal rateToKrw;

    @Column(nullable = false)
    private LocalDate validFrom;

    @Column(nullable = false)
    private LocalDate validTo;

    // 외부 API 에서 가져온 시각
    @Column(nullable = false)
    private LocalDateTime fetchedAt;

    @Builder
    private ExchangeRate(String currencyCode, BigDecimal rateToKrw, LocalDate validFrom, LocalDate validTo,
                         LocalDateTime fetchedAt) {
        this.currencyCode = currencyCode;
        this.rateToKrw = rateToKrw;
        this.validFrom = validFrom;
        this.validTo = validTo;
        this.fetchedAt = fetchedAt;
    }
}
