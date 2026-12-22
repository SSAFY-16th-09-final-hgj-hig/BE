package com.segwanbiseo.server.domain.exchange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.segwanbiseo.server.domain.exchange.entity.ExchangeRate;
import com.segwanbiseo.server.domain.exchange.entity.RateSource;
import com.segwanbiseo.server.domain.exchange.exception.ExchangeErrorCode;
import com.segwanbiseo.server.domain.exchange.repository.ExchangeRateRepository;
import com.segwanbiseo.server.domain.exchange.service.ExchangeRateService;
import com.segwanbiseo.server.domain.exchange.service.RateQuote;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@WithMockUser
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ExchangeRateApiTest {

    // 관세청 주간 환율은 일요일 ~ 토요일
    private static final LocalDate WEEK1 = LocalDate.of(2026, 12, 20);
    private static final LocalDate WEEK2 = LocalDate.of(2026, 12, 27);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ExchangeRateService exchangeRateService;

    @Autowired
    private ExchangeRateRepository repository;

    @BeforeEach
    void setUp() {
        saveKcs("USD", "1400", WEEK1);
        saveKcs("JPY", "9.5", WEEK1);
        saveKcs("USD", "1450", WEEK2);
        saveKcs("JPY", "9.25", WEEK2);
    }

    private void saveKcs(String currency, String rate, LocalDate validFrom) {
        repository.save(ExchangeRate.builder()
            .source(RateSource.KCS)
            .baseCurrency(currency)
            .quoteCurrency("KRW")
            .rate(new BigDecimal(rate))
            .validFrom(validFrom)
            .validTo(validFrom.plusDays(6))
            .fetchedAt(LocalDateTime.of(2026, 12, 19, 6, 0))
            .build());
    }

    @Test
    void 기준일이_속한_주의_환율을_쓴다() {
        RateQuote week1 = exchangeRateService.quote("USD", "KRW", LocalDate.of(2026, 12, 26), "KR");
        RateQuote week2 = exchangeRateService.quote("USD", "KRW", LocalDate.of(2026, 12, 27), "KR");

        assertThat(week1.rate()).isEqualByComparingTo("1400");
        assertThat(week2.rate()).isEqualByComparingTo("1450");
        assertThat(week2.official()).isTrue();
        assertThat(week2.crossed()).isFalse();
        assertThat(week2.substituted()).isFalse();
        assertThat(week2.convert(new BigDecimal("2"))).isEqualByComparingTo("2900");
    }

    @Test
    void 두_외화_사이는_원화를_거쳐_교차_환산한다() {
        // JPY 1 = 9.25 KRW, USD 1 = 1450 KRW -> JPY 1 = 9.25 / 1450 USD
        RateQuote quote = exchangeRateService.quote("JPY", "USD", WEEK2, "KR");

        assertThat(quote.rate()).isEqualByComparingTo("0.0063793103");
        assertThat(quote.crossed()).isTrue();
        assertThat(quote.legs()).hasSize(2);
        // 반올림된 비율(0.0063793103)을 곱하면 924.9999935 가 되지만, 원래 환율로 계산해 정확히 925
        assertThat(quote.convert(new BigDecimal("145000"))).isEqualByComparingTo("925");
    }

    @Test
    void 원화에서_외화로는_역수로_환산한다() {
        RateQuote quote = exchangeRateService.quote("KRW", "USD", WEEK2, "KR");

        assertThat(quote.rate()).isEqualByComparingTo("0.0006896552");
        assertThat(quote.crossed()).isFalse();
        assertThat(quote.convert(new BigDecimal("1450000"))).isEqualByComparingTo("1000");
    }

    @Test
    void 다른_관할의_계산이면_참고용_환산이다() {
        RateQuote quote = exchangeRateService.quote("JPY", "USD", WEEK2, "US");

        assertThat(quote.source()).isEqualTo(RateSource.KCS);
        assertThat(quote.official()).isFalse();
    }

    @Test
    void 기준일_주의_환율이_없으면_직전_유효_환율로_대체한다() {
        RateQuote quote = exchangeRateService.quote("USD", "KRW", LocalDate.of(2027, 1, 5), "KR");

        assertThat(quote.rate()).isEqualByComparingTo("1450");
        assertThat(quote.substituted()).isTrue();
        assertThat(quote.legs().getFirst().validFrom()).isEqualTo(WEEK2);
    }

    @Test
    void 기준일_이후의_환율은_쓰지_않는다() {
        assertThatThrownBy(() -> exchangeRateService.quote("USD", "KRW", LocalDate.of(2026, 12, 19), "KR"))
            .isInstanceOf(GeneralException.class)
            .extracting(e -> ((GeneralException) e).getErrorCode())
            .isEqualTo(ExchangeErrorCode.EXCHANGE_RATE_NOT_FOUND);
    }

    @Test
    void 환율이_없는_통화면_404_오류가_발생한다() {
        assertThatThrownBy(() -> exchangeRateService.quote("EUR", "KRW", WEEK2, "KR"))
            .isInstanceOf(GeneralException.class);
        assertThatThrownBy(() -> exchangeRateService.quote("JPY", "EUR", WEEK2, "KR"))
            .isInstanceOf(GeneralException.class);
    }

    @Test
    void 같은_통화는_환산하지_않는다() {
        RateQuote quote = exchangeRateService.quote("JPY", "JPY", WEEK2, "JP");

        assertThat(quote.rate()).isEqualByComparingTo("1");
        assertThat(quote.source()).isNull();
        assertThat(quote.legs()).isEmpty();
    }

    @Test
    void 환율_조회_API는_출처와_공식_여부_대체_여부를_함께_반환한다() throws Exception {
        mockMvc.perform(get("/api/v1/exchange-rates")
                .param("from", "JPY").param("to", "USD").param("date", "2027-01-05").param("jurisdiction", "KR"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.rate").value(0.0063793103))
            .andExpect(jsonPath("$.result.source").value("KCS"))
            .andExpect(jsonPath("$.result.sourceJurisdiction").value("KR"))
            .andExpect(jsonPath("$.result.official").value(true))
            .andExpect(jsonPath("$.result.referenceOnly").value(false))
            .andExpect(jsonPath("$.result.crossed").value(true))
            .andExpect(jsonPath("$.result.substituted").value(true))
            .andExpect(jsonPath("$.result.legs.length()").value(2))
            .andExpect(jsonPath("$.result.legs[0].baseCurrency").value("JPY"))
            .andExpect(jsonPath("$.result.legs[0].validFrom").value("2026-12-27"));
    }

    @Test
    void 관할을_지정하지_않으면_참고용으로_표시한다() throws Exception {
        mockMvc.perform(get("/api/v1/exchange-rates")
                .param("from", "USD").param("to", "KRW").param("date", "2026-12-28"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.official").value(false))
            .andExpect(jsonPath("$.result.referenceOnly").value(true));
    }

    @Test
    void 통화_형식이_잘못되면_400_없는_환율이면_404를_반환한다() throws Exception {
        mockMvc.perform(get("/api/v1/exchange-rates").param("from", "usd").param("to", "KRW"))
            .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/exchange-rates").param("from", "EUR").param("to", "KRW").param("date", "2026-12-28"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("EXCHANGE_404"));
    }
}
