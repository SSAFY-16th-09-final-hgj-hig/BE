package com.segwanbiseo.server.domain.exchange.collector;

import static org.assertj.core.api.Assertions.assertThat;

import com.segwanbiseo.server.domain.exchange.entity.ExchangeRate;
import com.segwanbiseo.server.domain.exchange.entity.RateSource;
import com.segwanbiseo.server.domain.exchange.repository.ExchangeRateRepository;
import com.segwanbiseo.server.domain.exchange.service.ExchangeRateService;
import com.segwanbiseo.server.domain.exchange.service.RateQuote;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@ActiveProfiles("test")
@SpringBootTest
@Transactional
class ExchangeRateCollectorTest {

    // 2026-12-29 (화)가 속한 주는 12-27 (일) ~ 01-02 (토)
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 29);
    private static final LocalDate THIS_WEEK = LocalDate.of(2026, 12, 27);

    @Autowired
    private ExchangeRateWriter writer;

    @Autowired
    private ExchangeRateRepository repository;

    @Autowired
    private ExchangeRateService exchangeRateService;

    private ExchangeRateCollector collector(int maxRetries, ExchangeRateProvider... providers) {
        CollectProperties properties = new CollectProperties(false, "-", "Asia/Seoul", 4, 6, maxRetries,
            Duration.ofMillis(1));
        return new ExchangeRateCollector(List.of(providers), writer, repository, properties);
    }

    private static LocalDate weekStart(LocalDate date) {
        return date.minusDays(date.getDayOfWeek().getValue() % 7);
    }

    /**
     * 기준일이 속한 주의 USD 환율을 돌려주는 가짜 관세청. responses 에 넣은 동작을 먼저 순서대로 쓴다
     */
    private static class FakeKcs implements ExchangeRateProvider {

        final List<LocalDate> calls = new ArrayList<>();
        final Deque<Function<LocalDate, List<FetchedRate>>> responses = new ArrayDeque<>();
        String usd = "1450";
        boolean enabled = true;

        @Override
        public RateSource source() {
            return RateSource.KCS;
        }

        @Override
        public boolean isEnabled() {
            return enabled;
        }

        @Override
        public int periodDays() {
            return 7;
        }

        @Override
        public List<FetchedRate> fetch(LocalDate date) {
            calls.add(date);
            if (!responses.isEmpty()) {
                return responses.poll().apply(date);
            }
            LocalDate from = weekStart(date);
            return List.of(new FetchedRate("USD", "KRW", new BigDecimal(usd), from, from.plusDays(6)));
        }
    }

    private static Function<LocalDate, List<FetchedRate>> fail(boolean retryable) {
        return date -> {
            throw new RateFetchException("실패", retryable);
        };
    }

    private void saveWeek(LocalDate validFrom, String rate) {
        repository.save(ExchangeRate.builder().source(RateSource.KCS).baseCurrency("USD").quoteCurrency("KRW")
            .rate(new BigDecimal(rate)).validFrom(validFrom).validTo(validFrom.plusDays(6))
            .fetchedAt(LocalDateTime.of(2026, 1, 1, 0, 0)).build());
    }

    @Test
    void 저장된_환율이_없으면_처음_정한_주_수만큼_과거부터_채운다() {
        FakeKcs kcs = new FakeKcs();

        CollectionResult result = collector(0, kcs).collect(TODAY).getFirst();

        assertThat(kcs.calls).containsExactly(TODAY.minusDays(21), TODAY.minusDays(14), TODAY.minusDays(7), TODAY);
        assertThat(result.succeeded()).isTrue();
        assertThat(result.created()).isEqualTo(4);
        assertThat(repository.findFirstBySourceOrderByValidFromDesc(RateSource.KCS))
            .get().extracting(ExchangeRate::getValidFrom).isEqualTo(THIS_WEEK);
    }

    @Test
    void 마지막으로_저장한_주_다음부터_빠진_주를_채운다() {
        saveWeek(THIS_WEEK.minusDays(21), "1400");
        FakeKcs kcs = new FakeKcs();

        collector(0, kcs).collect(TODAY);

        assertThat(kcs.calls).containsExactly(THIS_WEEK.minusDays(14), THIS_WEEK.minusDays(7), THIS_WEEK);
    }

    @Test
    void 이번_주는_매번_다시_받아_정정된_환율로_고친다() {
        saveWeek(THIS_WEEK, "1440");
        FakeKcs kcs = new FakeKcs();

        CollectionResult result = collector(0, kcs).collect(TODAY).getFirst();

        assertThat(kcs.calls).containsExactly(TODAY);
        assertThat(result.updated()).isEqualTo(1);
        assertThat(exchangeRateService.quote("USD", "KRW", TODAY, "KR").rate()).isEqualByComparingTo("1450");

        CollectionResult again = collector(0, kcs).collect(TODAY).getFirst();
        assertThat(again.unchanged()).isEqualTo(1);
        assertThat(again.updated()).isZero();
    }

    @Test
    void 빠진_주가_너무_많으면_최근_주만_채운다() {
        saveWeek(THIS_WEEK.minusDays(7 * 30), "1300");
        FakeKcs kcs = new FakeKcs();

        collector(0, kcs).collect(TODAY);

        // maxBackfill 6 -> 오늘 포함 최근 6주
        assertThat(kcs.calls).hasSize(6).last().isEqualTo(TODAY);
        assertThat(kcs.calls.getFirst()).isEqualTo(TODAY.minusDays(35));
    }

    @Test
    void 일시적_오류는_다시_시도해서_저장한다() {
        saveWeek(THIS_WEEK.minusDays(7), "1400");
        FakeKcs kcs = new FakeKcs();
        kcs.responses.add(fail(true));
        kcs.responses.add(fail(true));

        CollectionResult result = collector(3, kcs).collect(TODAY).getFirst();

        assertThat(kcs.calls).containsExactly(THIS_WEEK, THIS_WEEK, THIS_WEEK);
        assertThat(result.succeeded()).isTrue();
        assertThat(result.created()).isEqualTo(1);
    }

    @Test
    void 재시도해도_실패하면_기존_환율을_유지하고_직전_환율로_대체된다() {
        saveWeek(THIS_WEEK.minusDays(7), "1400");
        FakeKcs kcs = new FakeKcs();
        kcs.responses.add(fail(true));
        kcs.responses.add(fail(true));
        kcs.responses.add(fail(true));

        CollectionResult result = collector(2, kcs).collect(TODAY).getFirst();

        assertThat(kcs.calls).hasSize(3);
        assertThat(result.failedDates()).containsExactly(THIS_WEEK);
        assertThat(repository.count()).isEqualTo(1);
        RateQuote quote = exchangeRateService.quote("USD", "KRW", TODAY, "KR");
        assertThat(quote.rate()).isEqualByComparingTo("1400");
        assertThat(quote.substituted()).isTrue();
    }

    @Test
    void 다시_해도_같은_오류는_재시도하지_않고_다음_주는_계속_받는다() {
        saveWeek(THIS_WEEK.minusDays(14), "1400");
        FakeKcs kcs = new FakeKcs();
        kcs.responses.add(fail(false));

        CollectionResult result = collector(3, kcs).collect(TODAY).getFirst();

        assertThat(kcs.calls).containsExactly(THIS_WEEK.minusDays(7), THIS_WEEK);
        assertThat(result.failedDates()).containsExactly(THIS_WEEK.minusDays(7));
        assertThat(result.created()).isEqualTo(1);
    }

    @Test
    void 결과가_비어_있으면_실패로_기록한다() {
        saveWeek(THIS_WEEK.minusDays(7), "1400");
        FakeKcs kcs = new FakeKcs();
        kcs.responses.add(date -> List.of());

        CollectionResult result = collector(0, kcs).collect(TODAY).getFirst();

        assertThat(result.failedDates()).containsExactly(THIS_WEEK);
        assertThat(result.succeeded()).isFalse();
    }

    @Test
    void 설정이_없는_출처는_건너뛴다() {
        FakeKcs kcs = new FakeKcs();
        kcs.enabled = false;

        CollectionResult result = collector(0, kcs).collect(TODAY).getFirst();

        assertThat(result.skipped()).isTrue();
        assertThat(kcs.calls).isEmpty();
        assertThat(repository.count()).isZero();
    }

    @Test
    void 수집한_환율로_교차_환산을_조회할_수_있다() {
        FakeKcs kcs = new FakeKcs();
        kcs.responses.add(date -> List.of(
            new FetchedRate("USD", "KRW", new BigDecimal("1450"), THIS_WEEK, THIS_WEEK.plusDays(6)),
            new FetchedRate("JPY", "KRW", new BigDecimal("9.25"), THIS_WEEK, THIS_WEEK.plusDays(6))));
        saveWeek(THIS_WEEK.minusDays(7), "1400");

        collector(0, kcs).collect(TODAY);

        RateQuote quote = exchangeRateService.quote("JPY", "USD", TODAY, "KR");
        assertThat(quote.convert(new BigDecimal("145000"))).isEqualByComparingTo("925");
        assertThat(quote.substituted()).isFalse();
    }
}
