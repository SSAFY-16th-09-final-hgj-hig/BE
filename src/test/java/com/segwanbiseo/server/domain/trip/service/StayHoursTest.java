package com.segwanbiseo.server.domain.trip.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

class StayHoursTest {

    private static final LocalDate DEPARTURE = LocalDate.of(2026, 12, 24);
    private static final LocalDate RETURN = LocalDate.of(2026, 12, 28);

    private static void assertRange(StayHours stay, String min, String max) {
        assertThat(stay.min()).isEqualByComparingTo(min);
        assertThat(stay.max()).isEqualByComparingTo(max);
    }

    @Test
    void 출국과_입국_시각을_모두_알면_정확한_시간이다() {
        StayHours stay = StayHours.of(DEPARTURE, RETURN,
            OffsetDateTime.parse("2026-12-24T10:30:00+09:00"), OffsetDateTime.parse("2026-12-28T18:10:00+09:00"));

        assertRange(stay, "103.66", "103.66");
    }

    @Test
    void 시간대가_다른_시각도_실제_경과_시간으로_계산한다() {
        // 서울 12/24 10:00 출발 -> 뉴욕 12/24 10:00 도착 = 14시간
        StayHours stay = StayHours.of(DEPARTURE, DEPARTURE,
            OffsetDateTime.parse("2026-12-24T10:00:00+09:00"), OffsetDateTime.parse("2026-12-24T10:00:00-05:00"));

        assertRange(stay, "14", "14");
    }

    @Test
    void 시각을_모르면_출국일과_귀국일로_최소_최대_구간을_만든다() {
        // 가장 짧게: 12/25 0시 직전 출국 -> 12/28 0시 입국 = 72시간, 가장 길게: 12/24 0시 -> 12/29 0시 = 120시간
        assertRange(StayHours.of(DEPARTURE, RETURN, null, null), "72", "120");
    }

    @Test
    void 당일치기면_최소_0시간_최대_24시간이다() {
        assertRange(StayHours.of(DEPARTURE, DEPARTURE, null, null), "0", "24");
    }

    @Test
    void 출국_시각만_알면_입국은_귀국일_하루_안에서_구간을_만든다() {
        StayHours stay = StayHours.of(DEPARTURE, RETURN, OffsetDateTime.parse("2026-12-24T22:00:00+09:00"), null);

        // 12/24 22:00 -> 12/28 0시 = 74시간, -> 12/29 0시 = 98시간
        assertRange(stay, "74", "98");
    }

    @Test
    void 입국_시각만_알면_출국은_출국일_하루_안에서_구간을_만든다() {
        StayHours stay = StayHours.of(DEPARTURE, RETURN, null, OffsetDateTime.parse("2026-12-28T06:00:00+09:00"));

        // 12/25 0시 -> 12/28 06:00 = 78시간, 12/24 0시 -> = 102시간
        assertRange(stay, "78", "102");
    }

    @Test
    void 분_단위는_소수점_둘째_자리까지_버림으로_반영한다() {
        StayHours stay = StayHours.of(DEPARTURE, DEPARTURE,
            OffsetDateTime.parse("2026-12-24T10:00:00Z"), OffsetDateTime.parse("2026-12-24T11:20:00Z"));

        assertThat(stay.min()).isEqualTo(new BigDecimal("1.33"));
    }
}
