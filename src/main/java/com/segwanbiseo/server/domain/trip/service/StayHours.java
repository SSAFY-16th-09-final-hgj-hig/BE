package com.segwanbiseo.server.domain.trip.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * 해외 체류 시간 구간 (시간 단위). 출국·입국 시각을 모두 알면 min = max 이고,
 * 날짜만 알면 "가장 짧게 머문 경우 ~ 가장 길게 머문 경우"의 구간이 된다.
 *
 * <p>날짜만 아는 쪽은 그날 0시 ~ 다음 날 0시 사이 어딘가로 본다. 시각을 아는 쪽이 있으면 그 시간대를,
 * 둘 다 모르면 출국일·귀국일이 같은 시간대(보통 거주국)라고 본다.
 *
 * @param min 체류 시간 하한
 * @param max 체류 시간 상한
 */
public record StayHours(BigDecimal min, BigDecimal max) {

    private static final BigDecimal MINUTES_PER_HOUR = BigDecimal.valueOf(60);

    public static StayHours of(LocalDate departureDate, LocalDate returnDate,
                               OffsetDateTime departedAt, OffsetDateTime arrivedAt) {
        if (departedAt != null && arrivedAt != null) {
            BigDecimal exact = hoursBetween(departedAt, arrivedAt);
            return new StayHours(exact, exact);
        }
        ZoneOffset offset = departedAt != null ? departedAt.getOffset()
            : arrivedAt != null ? arrivedAt.getOffset() : ZoneOffset.UTC;

        // 가장 늦은 출국 ~ 가장 이른 입국 = 최소, 가장 이른 출국 ~ 가장 늦은 입국 = 최대
        OffsetDateTime earliestDeparture = departedAt != null ? departedAt : startOf(departureDate, offset);
        OffsetDateTime latestDeparture = departedAt != null ? departedAt : startOf(departureDate.plusDays(1), offset);
        OffsetDateTime earliestArrival = arrivedAt != null ? arrivedAt : startOf(returnDate, offset);
        OffsetDateTime latestArrival = arrivedAt != null ? arrivedAt : startOf(returnDate.plusDays(1), offset);

        BigDecimal min = hoursBetween(latestDeparture, earliestArrival).max(BigDecimal.ZERO);
        BigDecimal max = hoursBetween(earliestDeparture, latestArrival).max(BigDecimal.ZERO);
        return new StayHours(min, max);
    }

    private static OffsetDateTime startOf(LocalDate date, ZoneOffset offset) {
        return date.atStartOfDay().atOffset(offset);
    }

    /**
     * 분 단위까지 반영하고 소수점 둘째 자리 아래는 버린다 (예: 1시간 20분 = 1.33)
     */
    private static BigDecimal hoursBetween(OffsetDateTime from, OffsetDateTime to) {
        long minutes = Duration.between(from, to).toMinutes();
        return BigDecimal.valueOf(minutes).divide(MINUTES_PER_HOUR, 2, RoundingMode.DOWN);
    }
}
