package com.segwanbiseo.server.domain.exchange.collector;

import com.segwanbiseo.server.domain.exchange.entity.RateSource;
import java.time.LocalDate;
import java.util.List;

/**
 * 출처 하나의 수집 결과
 *
 * @param requestedDates 조회한 기준일
 * @param failedDates    재시도 후에도 실패한 기준일 (그 기간의 기존 데이터는 그대로 둔다)
 */
public record CollectionResult(
    RateSource source,
    boolean skipped,
    List<LocalDate> requestedDates,
    List<LocalDate> failedDates,
    int created,
    int updated,
    int unchanged
) {

    public static CollectionResult skipped(RateSource source) {
        return new CollectionResult(source, true, List.of(), List.of(), 0, 0, 0);
    }

    public boolean succeeded() {
        return !skipped && failedDates.isEmpty();
    }
}
